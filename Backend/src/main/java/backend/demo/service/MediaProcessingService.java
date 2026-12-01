package backend.demo.service;

import backend.demo.entity.AudioTrack;
import backend.demo.entity.MediaItem;
import backend.demo.entity.SubtitleTrack;
import backend.demo.entity.VideoQuality;
import backend.demo.exception.ApiException;
import backend.demo.repository.AudioTrackRepository;
import backend.demo.repository.MediaItemRepository;
import backend.demo.repository.SubtitleTrackRepository;
import backend.demo.repository.VideoQualityRepository;
import backend.demo.service.FfmpegMediaService.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MediaProcessingService {

    private final MediaItemRepository mediaRepo;
    private final VideoQualityRepository qualityRepo;
    private final AudioTrackRepository audioRepo;
    private final SubtitleTrackRepository subtitleRepo;
    private final MediaStorageService storageService;
    private final FfmpegMediaService ffmpegService;
    private final ConcurrentHashMap<String, ReentrantLock> mediaLocks = new ConcurrentHashMap<>();

    public MediaProcessingService(
            MediaItemRepository mediaRepo,
            VideoQualityRepository qualityRepo,
            AudioTrackRepository audioRepo,
            SubtitleTrackRepository subtitleRepo,
            MediaStorageService storageService,
            FfmpegMediaService ffmpegService) {
        this.mediaRepo = mediaRepo;
        this.qualityRepo = qualityRepo;
        this.audioRepo = audioRepo;
        this.subtitleRepo = subtitleRepo;
        this.storageService = storageService;
        this.ffmpegService = ffmpegService;
    }

    @Async("mediaExecutor")
    public void processUploadedMovieAsync(String mediaId) {
        processUploadedMovie(mediaId);
    }

    public void processUploadedMovie(String mediaId) {
        ReentrantLock lock = mediaLocks.computeIfAbsent(mediaId, k -> new ReentrantLock());
        lock.lock();
        Path tempDir = null;
        try {
            MediaItem media = requireMedia(mediaId);
            if (media.getSourceFilePath() == null || media.getSourceFilePath().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "No uploaded source video file to process");
            }
            Path sourceVideo = storageService.resolveSafe(media.getSourceFilePath());
            if (!Files.exists(sourceVideo)) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Stored source video file is missing");
            }

            updateStatus(mediaId, "ANALYZING", 15, null);
            MediaProbeResult probe = ffmpegService.probeMedia(sourceVideo);

            media = requireMedia(mediaId);
            media.setSourceWidth(probe.width());
            media.setSourceHeight(probe.height());
            media.setOriginalResolution(probe.width() + "x" + probe.height() + " (" + resolveResolutionTierName(probe.width(), probe.height()) + ")");
            media.setVideoCodec(probe.videoCodec());
            media.setAudioCodec(probe.audioCodec());
            media.setVideoBitrate(probe.videoBitrate());
            media.setFrameRate(probe.frameRate());
            media.setDurationSeconds(probe.durationSeconds());
            media.setDuration(formatDurationDisplay(probe.durationSeconds()));
            media.setUpdatedAt(Instant.now());
            mediaRepo.save(media);

            Path hlsDir = storageService.resolveMediaHlsDir(mediaId);
            storageService.deleteDirectoryRecursively(hlsDir);
            Files.createDirectories(hlsDir);
            tempDir = hlsDir.resolve("_tmp");
            Files.createDirectories(tempDir);

            // Clean previous quality rows & embedded tracks before re-creating
            qualityRepo.deleteAll(qualityRepo.findByMediaIdOrderByHeightAsc(mediaId));
            List<AudioTrack> existingAudios = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
            for (AudioTrack a : existingAudios) {
                if (a.getSourceStreamIndex() != null) {
                    audioRepo.delete(a);
                }
            }

            List<QualityRung> rungs = ffmpegService.resolveTargetRungs(probe.width(), probe.height());
            List<VideoQuality> qualityEntities = new ArrayList<>();
            for (QualityRung rung : rungs) {
                VideoQuality vq = new VideoQuality();
                vq.setMediaId(mediaId);
                vq.setQualityLabel(rung.label());
                vq.setDisplayLabel(rung.displayLabel());
                vq.setWidth(rung.maxWidth());
                vq.setHeight(rung.maxHeight());
                vq.setBitrateKbps(rung.bitrateKbps());
                vq.setCodec("h264");
                vq.setStatus("PENDING");
                qualityEntities.add(qualityRepo.save(vq));
            }

            // Prepare audio tracks (embedded + any uploaded external dubbed tracks)
            updateStatus(mediaId, "PROCESSING", 25, null);
            String origLang = media.getOriginalLanguage() != null && !media.getOriginalLanguage().isBlank()
                    ? media.getOriginalLanguage()
                    : "Original";

            for (int i = 0; i < probe.audioStreams().size(); i++) {
                ProbedAudioStream stream = probe.audioStreams().get(i);
                String langCode = "und".equals(stream.languageCode())
                        ? guessCodeFromLanguageName(origLang, "en")
                        : stream.languageCode();
                String langName = "Original".equalsIgnoreCase(stream.languageName())
                        ? ffmpegService.resolveLanguageName(langCode, origLang)
                        : stream.languageName();

                AudioTrack track = new AudioTrack();
                track.setMediaId(mediaId);
                track.setLanguageCode(langCode);
                track.setLanguageName(langName);
                track.setTrackName(i == 0 ? langName + " (Original)" : langName);
                track.setFilePath("embedded:" + stream.streamIndex());
                track.setCodec("aac");
                track.setChannels(stream.channels());
                track.setSourceStreamIndex(stream.streamIndex());
                track.setOriginalTrack(i == 0);
                boolean anyDefaultExists = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId)
                        .stream().anyMatch(AudioTrack::isDefaultTrack);
                track.setDefaultTrack(i == 0 && !anyDefaultExists);
                track.setStatus("PROCESSING");
                track = audioRepo.save(track);

                Path audioHlsDir = hlsDir.resolve("a_" + track.getId());
                ffmpegService.transcodeEmbeddedAudio(sourceVideo, stream.streamIndex(), audioHlsDir);
                track.setPlaylistPath(storageService.toRelativePath(audioHlsDir.resolve("index.m3u8")));
                track.setStatus("READY");
                audioRepo.save(track);
            }

            // Re-package any previously uploaded external audio tracks
            for (AudioTrack extAudio : audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId)) {
                if (extAudio.getSourceStreamIndex() == null && extAudio.getFilePath() != null) {
                    Path audioPath = storageService.resolveSafe(extAudio.getFilePath());
                    if (Files.exists(audioPath)) {
                        extAudio.setStatus("PROCESSING");
                        audioRepo.save(extAudio);
                        Path audioHlsDir = hlsDir.resolve("a_" + extAudio.getId());
                        ffmpegService.transcodeExternalAudio(audioPath, probe.durationSeconds(), audioHlsDir);
                        extAudio.setPlaylistPath(storageService.toRelativePath(audioHlsDir.resolve("index.m3u8")));
                        extAudio.setStatus("READY");
                        audioRepo.save(extAudio);
                    }
                }
            }

            // Extract text-based embedded subtitles if present and none already stored for that language
            List<SubtitleTrack> currentSubs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
            for (ProbedSubtitleStream subStream : probe.subtitleStreams()) {
                boolean alreadyExists = currentSubs.stream()
                        .anyMatch(s -> s.getLanguageCode().equalsIgnoreCase(subStream.languageCode()));
                if (!alreadyExists) {
                    Path tmpVtt = tempDir.resolve("sub_" + subStream.streamIndex() + ".vtt");
                    ffmpegService.extractEmbeddedSubtitleVtt(sourceVideo, subStream.streamIndex(), tmpVtt);
                    String vttContent = Files.readString(tmpVtt, StandardCharsets.UTF_8);
                    String cleanVtt = ffmpegService.convertAndValidateSubtitleToVtt(vttContent, "vtt");
                    String relSubPath = storageService.storeSubtitleText(mediaId, subStream.languageCode(), cleanVtt);

                    SubtitleTrack st = new SubtitleTrack();
                    st.setMediaId(mediaId);
                    st.setLanguageCode(subStream.languageCode());
                    st.setLanguageName(subStream.languageName());
                    st.setDisplayName(subStream.languageName());
                    st.setFilePath(relSubPath);
                    st.setSubtitleFormat("vtt");
                    st.setDefaultTrack(false);
                    st.setStatus("READY");
                    subtitleRepo.save(st);
                }
            }

            // Transcode supported video quality renditions without upscaling
            int totalRungs = qualityEntities.size();
            for (int i = 0; i < totalRungs; i++) {
                VideoQuality vq = qualityEntities.get(i);
                QualityRung rung = rungs.get(i);
                int progressPct = 35 + (int) Math.round(((double) i / Math.max(1, totalRungs)) * 45.0);
                updateStatus(mediaId, "TRANSCODING", progressPct, null);

                vq.setStatus("TRANSCODING");
                qualityRepo.save(vq);

                Path qualityDir = hlsDir.resolve("v_" + rung.label());
                ffmpegService.transcodeVideoRendition(sourceVideo, qualityDir, rung);

                vq.setPlaylistPath(storageService.toRelativePath(qualityDir.resolve("index.m3u8")));
                vq.setStatus("READY");
                qualityRepo.save(vq);
            }

            updateStatus(mediaId, "PACKAGING", 90, null);
            rebuildMasterPlaylist(mediaId);
            syncMediaLanguagesFromTracks(mediaId);
            validateGeneratedOutputs(mediaId);

            updateStatus(mediaId, "READY", 100, null);
        } catch (Exception ex) {
            String err = ex.getMessage() != null ? ex.getMessage() : "Video processing failed";
            if (err.length() > 950) err = err.substring(0, 950);
            updateStatus(mediaId, "FAILED", 0, err);
        } finally {
            if (tempDir != null) {
                try {
                    storageService.deleteDirectoryRecursively(tempDir);
                } catch (IOException ignored) {
                    // best effort temp cleanup
                }
            }
            lock.unlock();
        }
    }

    public AudioTrack addDubbedAudioTrack(
            String mediaId,
            MultipartFile file,
            String languageCode,
            String languageName,
            String trackName,
            boolean makeDefault) {
        MediaItem media = requireMedia(mediaId);
        String normCode = ffmpegService.normalizeLanguageCode(languageCode, "en");
        String resolvedLangName = ffmpegService.resolveLanguageName(normCode, languageName);
        String resolvedTrackName = (trackName != null && !trackName.isBlank())
                ? trackName.trim()
                : resolvedLangName;

        String relAudioPath = storageService.storeAudioSource(mediaId, normCode, file);
        Path absAudioPath = storageService.resolveSafe(relAudioPath);

        ProbedAudioStream probed;
        try {
            probed = ffmpegService.probeAudio(absAudioPath);
        } catch (RuntimeException ex) {
            storageService.deleteRelativePath(relAudioPath);
            throw ex;
        }

        if (makeDefault) {
            clearDefaultAudio(mediaId);
        }

        boolean hasAnyAudio = !audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId).isEmpty();
        AudioTrack track = new AudioTrack();
        track.setMediaId(mediaId);
        track.setLanguageCode(normCode);
        track.setLanguageName(resolvedLangName);
        track.setTrackName(resolvedTrackName);
        track.setFilePath(relAudioPath);
        track.setCodec("aac");
        track.setChannels(probed.channels());
        track.setOriginalTrack(false);
        track.setDefaultTrack(makeDefault || !hasAnyAudio);
        track.setStatus("PROCESSING");
        track = audioRepo.save(track);

        ReentrantLock lock = mediaLocks.computeIfAbsent(mediaId, k -> new ReentrantLock());
        lock.lock();
        try {
            Path hlsDir = storageService.resolveMediaHlsDir(mediaId);
            Path audioHlsDir = hlsDir.resolve("a_" + track.getId());
            ffmpegService.transcodeExternalAudio(absAudioPath, media.getDurationSeconds(), audioHlsDir);
            track.setPlaylistPath(storageService.toRelativePath(audioHlsDir.resolve("index.m3u8")));
            track.setStatus("READY");
            track = audioRepo.save(track);

            syncMediaLanguagesFromTracks(mediaId);
            if (hasReadyQualities(mediaId)) {
                rebuildMasterPlaylist(mediaId);
            }
            return track;
        } catch (RuntimeException ex) {
            track.setStatus("FAILED");
            track.setErrorMessage(ex.getMessage());
            audioRepo.save(track);
            throw ex;
        } finally {
            lock.unlock();
        }
    }

    @Transactional
    public List<AudioTrack> setDefaultAudioTrack(String mediaId, Long trackId) {
        requireMedia(mediaId);
        List<AudioTrack> tracks = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
        AudioTrack target = tracks.stream()
                .filter(t -> t.getId().equals(trackId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Audio track not found"));
        for (AudioTrack t : tracks) {
            t.setDefaultTrack(t.getId().equals(target.getId()));
        }
        audioRepo.saveAll(tracks);
        if (hasReadyQualities(mediaId)) {
            rebuildMasterPlaylist(mediaId);
        }
        return audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
    }

    @Transactional
    public void removeAudioTrack(String mediaId, Long trackId) {
        requireMedia(mediaId);
        List<AudioTrack> tracks = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
        AudioTrack target = tracks.stream()
                .filter(t -> t.getId().equals(trackId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Audio track not found"));
        boolean wasDefault = target.isDefaultTrack();
        if (target.getSourceStreamIndex() == null) {
            storageService.deleteRelativePath(target.getFilePath());
        }
        if (target.getPlaylistPath() != null) {
            Path p = storageService.resolveSafe(target.getPlaylistPath());
            storageService.deleteRelativePath(storageService.toRelativePath(p.getParent()));
        }
        audioRepo.delete(target);

        List<AudioTrack> remaining = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
        if (wasDefault && !remaining.isEmpty()) {
            remaining.get(0).setDefaultTrack(true);
            audioRepo.save(remaining.get(0));
        }
        syncMediaLanguagesFromTracks(mediaId);
        if (hasReadyQualities(mediaId)) {
            rebuildMasterPlaylist(mediaId);
        }
    }

    public SubtitleTrack addSubtitleTrack(
            String mediaId,
            MultipartFile file,
            String languageCode,
            String languageName,
            String displayName,
            boolean makeDefault) {
        requireMedia(mediaId);
        String ext = storageService.validateSubtitleUpload(file);
        String rawContent;
        try {
            rawContent = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to read uploaded subtitle file");
        }
        String vttContent = ffmpegService.convertAndValidateSubtitleToVtt(rawContent, ext);

        String normCode = ffmpegService.normalizeLanguageCode(languageCode, "en");
        String resolvedLangName = ffmpegService.resolveLanguageName(normCode, languageName);
        String resolvedDisplayName = (displayName != null && !displayName.isBlank())
                ? displayName.trim()
                : resolvedLangName;

        if (makeDefault) {
            clearDefaultSubtitle(mediaId);
        }

        String relPath = storageService.storeSubtitleText(mediaId, normCode, vttContent);
        SubtitleTrack track = new SubtitleTrack();
        track.setMediaId(mediaId);
        track.setLanguageCode(normCode);
        track.setLanguageName(resolvedLangName);
        track.setDisplayName(resolvedDisplayName);
        track.setFilePath(relPath);
        track.setSubtitleFormat(ext);
        track.setDefaultTrack(makeDefault);
        track.setStatus("READY");
        track = subtitleRepo.save(track);

        if (hasReadyQualities(mediaId)) {
            rebuildMasterPlaylist(mediaId);
        }
        return track;
    }

    @Transactional
    public List<SubtitleTrack> setDefaultSubtitleTrack(String mediaId, Long subId) {
        requireMedia(mediaId);
        List<SubtitleTrack> subs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
        SubtitleTrack target = subs.stream()
                .filter(s -> s.getId().equals(subId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subtitle track not found"));
        for (SubtitleTrack s : subs) {
            s.setDefaultTrack(s.getId().equals(target.getId()));
        }
        subtitleRepo.saveAll(subs);
        if (hasReadyQualities(mediaId)) {
            rebuildMasterPlaylist(mediaId);
        }
        return subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
    }

    @Transactional
    public void removeSubtitleTrack(String mediaId, Long subId) {
        requireMedia(mediaId);
        SubtitleTrack target = subtitleRepo.findById(subId)
                .filter(s -> s.getMediaId().equals(mediaId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subtitle track not found"));
        storageService.deleteRelativePath(target.getFilePath());
        if (target.getPlaylistPath() != null) {
            Path p = storageService.resolveSafe(target.getPlaylistPath());
            storageService.deleteRelativePath(storageService.toRelativePath(p.getParent()));
        }
        subtitleRepo.delete(target);

        if (hasReadyQualities(mediaId)) {
            rebuildMasterPlaylist(mediaId);
        }
    }

    public void rebuildMasterPlaylist(String mediaId) {
        MediaItem media = requireMedia(mediaId);
        List<VideoQuality> readyQualities = qualityRepo.findByMediaIdOrderByHeightAsc(mediaId).stream()
                .filter(q -> "READY".equals(q.getStatus()))
                .toList();
        if (readyQualities.isEmpty()) {
            return;
        }

        List<AudioTrack> readyAudios = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId).stream()
                .filter(a -> "READY".equals(a.getStatus()) && a.getPlaylistPath() != null)
                .toList();
        List<SubtitleTrack> subs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);

        Path hlsDir = storageService.resolveMediaHlsDir(mediaId);
        try {
            Files.createDirectories(hlsDir);
            int dur = media.getDurationSeconds() != null && media.getDurationSeconds() > 0
                    ? media.getDurationSeconds()
                    : 60;
            for (SubtitleTrack sub : subs) {
                Path subDir = hlsDir.resolve("sub_" + sub.getId());
                Files.createDirectories(subDir);
                String vttText = storageService.readText(sub.getFilePath());
                Files.writeString(subDir.resolve("subtitles.vtt"), vttText, StandardCharsets.UTF_8);
                String subPlaylist = ffmpegService.buildSubtitleHlsPlaylist("subtitles.vtt", dur);
                Path subPlaylistPath = subDir.resolve("sub.m3u8");
                Files.writeString(subPlaylistPath, subPlaylist, StandardCharsets.UTF_8);
                sub.setPlaylistPath(storageService.toRelativePath(subPlaylistPath));
                subtitleRepo.save(sub);
            }

            String master = ffmpegService.generateMasterPlaylist(readyQualities, readyAudios, subs);
            Path masterPath = hlsDir.resolve("master.m3u8");
            Files.writeString(masterPath, master, StandardCharsets.UTF_8);

            media.setMasterPlaylistPath(storageService.toRelativePath(masterPath));
            media.setUpdatedAt(Instant.now());
            mediaRepo.save(media);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to write HLS playlists");
        }
    }

    public void deleteAllMediaAssets(String mediaId) {
        qualityRepo.deleteByMediaId(mediaId);
        audioRepo.deleteByMediaId(mediaId);
        subtitleRepo.deleteByMediaId(mediaId);
        storageService.deleteMediaDirectory(mediaId);
    }

    private void validateGeneratedOutputs(String mediaId) {
        MediaItem media = requireMedia(mediaId);
        if (media.getMasterPlaylistPath() == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Master HLS playlist was not generated");
        }
        Path master = storageService.resolveSafe(media.getMasterPlaylistPath());
        if (!Files.exists(master)) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Master HLS playlist file is missing on disk");
        }
        List<VideoQuality> qualities = qualityRepo.findByMediaIdOrderByHeightAsc(mediaId);
        if (qualities.isEmpty() || qualities.stream().noneMatch(q -> "READY".equals(q.getStatus()))) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "No playable video quality renditions were produced");
        }
        for (VideoQuality q : qualities) {
            if ("READY".equals(q.getStatus())) {
                Path qp = storageService.resolveSafe(q.getPlaylistPath());
                if (!Files.exists(qp)) {
                    throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                            "Rendition playlist missing for " + q.getQualityLabel());
                }
            }
        }
    }

    private void syncMediaLanguagesFromTracks(String mediaId) {
        MediaItem media = requireMedia(mediaId);
        List<String> langs = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId).stream()
                .map(AudioTrack::getLanguageName)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
        if (!langs.isEmpty()) {
            media.setLanguages(langs);
            media.setUpdatedAt(Instant.now());
            mediaRepo.save(media);
        }
    }

    private void clearDefaultAudio(String mediaId) {
        List<AudioTrack> list = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
        list.forEach(t -> t.setDefaultTrack(false));
        audioRepo.saveAll(list);
    }

    private void clearDefaultSubtitle(String mediaId) {
        List<SubtitleTrack> list = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
        list.forEach(s -> s.setDefaultTrack(false));
        subtitleRepo.saveAll(list);
    }

    private boolean hasReadyQualities(String mediaId) {
        return qualityRepo.findByMediaIdOrderByHeightAsc(mediaId).stream()
                .anyMatch(q -> "READY".equals(q.getStatus()));
    }

    private void updateStatus(String mediaId, String status, int progress, String error) {
        MediaItem media = requireMedia(mediaId);
        media.setProcessingStatus(status);
        media.setProcessingProgress(progress);
        media.setProcessingError(error);
        media.setUpdatedAt(Instant.now());
        mediaRepo.save(media);
    }

    private MediaItem requireMedia(String mediaId) {
        return mediaRepo.findById(mediaId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media item not found"));
    }

    private String resolveResolutionTierName(int w, int h) {
        if (h >= 2160 || w >= 3840) return "4K UHD";
        if (h >= 1440 || w >= 2560) return "2K QHD";
        if (h >= 1080 || w >= 1920) return "1080p Full HD";
        if (h >= 720 || w >= 1280) return "720p HD";
        if (h >= 480 || w >= 854) return "480p SD";
        return h + "p";
    }

    private String formatDurationDisplay(int seconds) {
        if (seconds < 60) return "1 min";
        int hours = seconds / 3600;
        int minutes = (seconds % 3600) / 60;
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        return minutes + " min";
    }

    private String guessCodeFromLanguageName(String name, String fallback) {
        if (name == null || name.isBlank()) return fallback;
        return switch (name.trim().toLowerCase(Locale.ROOT)) {
            case "telugu" -> "te";
            case "hindi" -> "hi";
            case "english" -> "en";
            case "tamil" -> "ta";
            case "kannada" -> "kn";
            case "malayalam" -> "ml";
            case "bengali" -> "bn";
            case "marathi" -> "mr";
            case "punjabi" -> "pa";
            case "spanish" -> "es";
            case "french" -> "fr";
            case "german" -> "de";
            case "japanese" -> "ja";
            case "korean" -> "ko";
            default -> name.trim().toLowerCase(Locale.ROOT).substring(0, Math.min(2, name.trim().length()));
        };
    }
}
