package backend.demo.service;

import backend.demo.entity.AudioTrack;
import backend.demo.entity.Episode;
import backend.demo.entity.MediaItem;
import backend.demo.entity.SportsEvent;
import backend.demo.entity.SubtitleTrack;
import backend.demo.entity.VideoQuality;
import backend.demo.exception.ApiException;
import backend.demo.repository.AudioTrackRepository;
import backend.demo.repository.EpisodeRepository;
import backend.demo.repository.MediaItemRepository;
import backend.demo.repository.SportsEventRepository;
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
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class MediaProcessingService {

    private static final Logger log = LoggerFactory.getLogger(MediaProcessingService.class);

    @FunctionalInterface
    private interface StatusUpdater {
        void update(String status, int progress, String error);
    }

    private final MediaItemRepository mediaRepo;
    private final EpisodeRepository episodeRepo;
    private final SportsEventRepository sportsRepo;
    private final VideoQualityRepository qualityRepo;
    private final AudioTrackRepository audioRepo;
    private final SubtitleTrackRepository subtitleRepo;
    private final MediaStorageService storageService;
    private final FfmpegMediaService ffmpegService;
    private final ConcurrentHashMap<String, ReentrantLock> assetLocks = new ConcurrentHashMap<>();

    public MediaProcessingService(
            MediaItemRepository mediaRepo,
            EpisodeRepository episodeRepo,
            SportsEventRepository sportsRepo,
            VideoQualityRepository qualityRepo,
            AudioTrackRepository audioRepo,
            SubtitleTrackRepository subtitleRepo,
            MediaStorageService storageService,
            FfmpegMediaService ffmpegService) {
        this.mediaRepo = mediaRepo;
        this.episodeRepo = episodeRepo;
        this.sportsRepo = sportsRepo;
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
        MediaItem initial = requireMedia(mediaId);
        if (initial.getSourceFilePath() == null || initial.getSourceFilePath().isBlank()) {
            updateMovieStatus(mediaId, "FAILED", 0, "No uploaded source video file to process");
            return;
        }
        String origLang = initial.getOriginalLanguage();
        String relSource = initial.getSourceFilePath();

        runLockedPipeline(
                mediaId,
                relSource,
                origLang,
                (status, progress, error) -> updateMovieStatus(mediaId, status, progress, error),
                (probe, generatedThumbUrl) -> {
                    MediaItem media = requireMedia(mediaId);
                    media.setSourceWidth(probe.width());
                    media.setSourceHeight(probe.height());
                    media.setOriginalResolution(probe.width() + "x" + probe.height()
                            + " (" + resolveResolutionTierName(probe.width(), probe.height()) + ")");
                    media.setVideoCodec(probe.videoCodec());
                    media.setAudioCodec(probe.audioCodec());
                    media.setVideoBitrate(probe.videoBitrate());
                    media.setFrameRate(probe.frameRate());
                    media.setDurationSeconds(probe.durationSeconds());
                    media.setDuration(formatDurationDisplay(probe.durationSeconds()));
                    if (generatedThumbUrl != null) {
                        if (media.getThumbnailUrl() == null || media.getThumbnailUrl().isBlank()) {
                            media.setThumbnailUrl(generatedThumbUrl);
                        }
                        if (media.getImage() == null || media.getImage().isBlank()) {
                            media.setImage(generatedThumbUrl);
                        }
                    }
                    media.setUpdatedAt(Instant.now());
                    mediaRepo.save(media);
                }
        );
    }

    @Async("mediaExecutor")
    public void processEpisodeAsync(Long episodeId) {
        processEpisode(episodeId);
    }

    public void processEpisode(Long episodeId) {
        Episode initial = requireEpisode(episodeId);
        if (initial.getSourceFilePath() == null || initial.getSourceFilePath().isBlank()) {
            updateEpisodeStatus(episodeId, "FAILED", 0, "No uploaded source episode video file to process");
            return;
        }
        String assetKey = initial.mediaAssetKey();
        String relSource = initial.getSourceFilePath();
        String origLang = initial.getOriginalLanguage();

        runLockedPipeline(
                assetKey,
                relSource,
                origLang,
                (status, progress, error) -> updateEpisodeStatus(episodeId, status, progress, error),
                (probe, generatedThumbUrl) -> {
                    Episode ep = requireEpisode(episodeId);
                    ep.setSourceWidth(probe.width());
                    ep.setSourceHeight(probe.height());
                    ep.setOriginalResolution(probe.width() + "x" + probe.height()
                            + " (" + resolveResolutionTierName(probe.width(), probe.height()) + ")");
                    ep.setVideoCodec(probe.videoCodec());
                    ep.setAudioCodec(probe.audioCodec());
                    ep.setVideoBitrate(probe.videoBitrate());
                    ep.setFrameRate(probe.frameRate());
                    ep.setDurationSeconds(probe.durationSeconds());
                    ep.setDuration(formatDurationDisplay(probe.durationSeconds()));
                    if (generatedThumbUrl != null && (ep.getThumbnailUrl() == null || ep.getThumbnailUrl().isBlank())) {
                        ep.setThumbnailUrl(generatedThumbUrl);
                    }
                    ep.setUpdatedAt(Instant.now());
                    episodeRepo.save(ep);
                }
        );
    }

    @Async("mediaExecutor")
    public void ensureHeroPreviewAsync(String assetKey, String sourceRelPath, int durationSeconds) {
        if (assetKey == null || assetKey.isBlank() || sourceRelPath == null || sourceRelPath.isBlank()) {
            return;
        }
        if (storageService.heroPreviewExists(assetKey)) {
            return;
        }
        ReentrantLock lock = assetLocks.computeIfAbsent(assetKey, k -> new ReentrantLock());
        if (!lock.tryLock()) {
            return;
        }
        try {
            if (storageService.heroPreviewExists(assetKey)) {
                return;
            }
            Path sourceVideo = storageService.resolveSafe(sourceRelPath);
            if (!Files.exists(sourceVideo)) {
                return;
            }
            Path previewOut = storageService.resolveHeroPreviewOutput(assetKey);
            int resolvedDur = durationSeconds > 0 ? durationSeconds : 15;
            ffmpegService.extractHeroPreviewClip(sourceVideo, previewOut, resolvedDur);
        } catch (Exception ignored) {
            // Preview generation failure falls back cleanly to poster/backdrop image
        } finally {
            lock.unlock();
        }
    }

    @Async("mediaExecutor")
    @EventListener(ApplicationReadyEvent.class)
    public void warmExistingHeroPreviews() {
        // Hero banner videos come exclusively from admin-uploaded Trailer video files.
    }

    @Async("mediaExecutor")
    public void processSportsHighlightAsync(String eventId, String relSourcePath) {
        processSportsHighlight(eventId, relSourcePath);
    }

    public void processSportsHighlight(String eventId, String relSourcePath) {
        requireSportsEvent(eventId);
        if (relSourcePath == null || relSourcePath.isBlank()) {
            updateSportsHighlightStatus(eventId, "FAILED", null);
            return;
        }
        String assetKey = "sport-" + eventId;
        runLockedPipeline(
                assetKey,
                relSourcePath,
                "English",
                (status, progress, error) -> updateSportsHighlightStatus(eventId, status, null),
                (probe, thumbUrl) -> {
                    // Metadata recorded on quality/audio/subtitle tables under sport-<eventId>
                }
        );
    }

    @FunctionalInterface
    private interface ProbeMetadataApplier {
        void apply(MediaProbeResult probe, String generatedThumbnailUrl);
    }

    private void runLockedPipeline(
            String assetKey,
            String sourceRelPath,
            String originalLanguage,
            StatusUpdater statusUpdater,
            ProbeMetadataApplier metadataApplier) {
        ReentrantLock lock = assetLocks.computeIfAbsent(assetKey, k -> new ReentrantLock());
        lock.lock();
        Path tempDir = null;
        try {
            Path sourceVideo = storageService.resolveSafe(sourceRelPath);
            if (!Files.exists(sourceVideo)) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Stored source video file is missing");
            }

            statusUpdater.update("PROCESSING", 15, null);
            MediaProbeResult probe = ffmpegService.probeMedia(sourceVideo);

            String generatedThumbUrl = null;
            try {
                Path thumbOut = storageService.resolvePosterOutput(assetKey, "thumb.jpg");
                ffmpegService.extractThumbnail(sourceVideo, thumbOut, probe.durationSeconds());
                if (Files.exists(thumbOut)) {
                    generatedThumbUrl = "/api/media-assets/" + assetKey + "/poster/thumb.jpg";
                }
            } catch (RuntimeException ignored) {
                // Thumbnail extraction failure shouldn't fail full HLS transcode
            }

            try {
                Path previewOut = storageService.resolveHeroPreviewOutput(assetKey);
                if (!Files.exists(previewOut)) {
                    ffmpegService.extractHeroPreviewClip(sourceVideo, previewOut, probe.durationSeconds());
                }
            } catch (RuntimeException ignored) {
                // Preview clip failure shouldn't fail full HLS transcode
            }

            try {
                if (!storageService.guestPreviewExists(assetKey)) {
                    Path guestPreviewOut = storageService.resolveGuestPreviewOutput(assetKey);
                    ffmpegService.extractGuestPreviewClip(sourceVideo, guestPreviewOut, probe.durationSeconds());
                }
            } catch (RuntimeException ex) {
                log.warn("Guest preview generation failed for media asset {}", assetKey, ex);
            }

            metadataApplier.apply(probe, generatedThumbUrl);

            Path hlsDir = storageService.resolveMediaHlsDir(assetKey);
            storageService.deleteDirectoryRecursively(hlsDir);
            Files.createDirectories(hlsDir);
            tempDir = hlsDir.resolve("_tmp");
            Files.createDirectories(tempDir);

            qualityRepo.deleteAll(qualityRepo.findByMediaIdOrderByHeightAsc(assetKey));
            List<AudioTrack> existingAudios = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
            for (AudioTrack a : existingAudios) {
                if (a.getSourceStreamIndex() != null) {
                    audioRepo.delete(a);
                }
            }

            List<QualityRung> rungs = ffmpegService.resolveTargetRungs(probe.width(), probe.height());
            List<VideoQuality> qualityEntities = new ArrayList<>();
            for (QualityRung rung : rungs) {
                VideoQuality vq = new VideoQuality();
                vq.setMediaId(assetKey);
                vq.setQualityLabel(rung.label());
                vq.setDisplayLabel(rung.displayLabel());
                vq.setWidth(rung.maxWidth());
                vq.setHeight(rung.maxHeight());
                vq.setBitrateKbps(rung.bitrateKbps());
                vq.setCodec("h264");
                vq.setStatus("PENDING");
                qualityEntities.add(qualityRepo.save(vq));
            }

            statusUpdater.update("PROCESSING", 25, null);
            String origLang = (originalLanguage != null && !originalLanguage.isBlank())
                    ? originalLanguage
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
                track.setMediaId(assetKey);
                track.setLanguageCode(langCode);
                track.setLanguageName(langName);
                track.setTrackName(i == 0 ? langName + " (Original)" : langName);
                track.setFilePath("embedded:" + stream.streamIndex());
                track.setCodec("aac");
                track.setChannels(stream.channels());
                track.setSourceStreamIndex(stream.streamIndex());
                track.setOriginalTrack(i == 0);
                boolean anyDefaultExists = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey)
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

            for (AudioTrack extAudio : audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey)) {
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

            List<SubtitleTrack> currentSubs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
            for (ProbedSubtitleStream subStream : probe.subtitleStreams()) {
                boolean alreadyExists = currentSubs.stream()
                        .anyMatch(s -> s.getLanguageCode().equalsIgnoreCase(subStream.languageCode()));
                if (!alreadyExists) {
                    Path tmpVtt = tempDir.resolve("sub_" + subStream.streamIndex() + ".vtt");
                    ffmpegService.extractEmbeddedSubtitleVtt(sourceVideo, subStream.streamIndex(), tmpVtt);
                    String vttContent = Files.readString(tmpVtt, StandardCharsets.UTF_8);
                    String cleanVtt = ffmpegService.convertAndValidateSubtitleToVtt(vttContent, "vtt");
                    String relSubPath = storageService.storeSubtitleText(assetKey, subStream.languageCode(), cleanVtt);

                    SubtitleTrack st = new SubtitleTrack();
                    st.setMediaId(assetKey);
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

            int totalRungs = qualityEntities.size();
            for (int i = 0; i < totalRungs; i++) {
                VideoQuality vq = qualityEntities.get(i);
                QualityRung rung = rungs.get(i);
                int progressPct = 35 + (int) Math.round(((double) i / Math.max(1, totalRungs)) * 45.0);
                statusUpdater.update("TRANSCODING", progressPct, null);

                vq.setStatus("TRANSCODING");
                qualityRepo.save(vq);

                Path qualityDir = hlsDir.resolve("v_" + rung.label());
                ffmpegService.transcodeVideoRendition(sourceVideo, qualityDir, rung);

                vq.setPlaylistPath(storageService.toRelativePath(qualityDir.resolve("index.m3u8")));
                vq.setStatus("READY");
                qualityRepo.save(vq);
            }

            statusUpdater.update("GENERATING_HLS", 90, null);
            rebuildMasterPlaylist(assetKey);
            syncAssetLanguagesFromTracks(assetKey);
            validateGeneratedOutputs(assetKey);

            statusUpdater.update("READY", 100, null);
        } catch (Exception ex) {
            String err = ex.getMessage() != null ? ex.getMessage() : "Video processing failed";
            if (err.length() > 950) err = err.substring(0, 950);
            statusUpdater.update("FAILED", 0, err);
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
            String assetKey,
            MultipartFile file,
            String languageCode,
            String languageName,
            String trackName,
            boolean makeDefault) {
        ensureAssetExists(assetKey);
        Integer durationSeconds = resolveAssetDurationSeconds(assetKey);
        String normCode = ffmpegService.normalizeLanguageCode(languageCode, "en");
        String resolvedLangName = ffmpegService.resolveLanguageName(normCode, languageName);
        String resolvedTrackName = (trackName != null && !trackName.isBlank())
                ? trackName.trim()
                : resolvedLangName;

        String relAudioPath = storageService.storeAudioSource(assetKey, normCode, file);
        Path absAudioPath = storageService.resolveSafe(relAudioPath);

        ProbedAudioStream probed;
        try {
            probed = ffmpegService.probeAudio(absAudioPath);
        } catch (RuntimeException ex) {
            storageService.deleteRelativePath(relAudioPath);
            throw ex;
        }

        if (makeDefault) {
            clearDefaultAudio(assetKey);
        }

        boolean hasAnyAudio = !audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey).isEmpty();
        AudioTrack track = new AudioTrack();
        track.setMediaId(assetKey);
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

        ReentrantLock lock = assetLocks.computeIfAbsent(assetKey, k -> new ReentrantLock());
        lock.lock();
        try {
            Path hlsDir = storageService.resolveMediaHlsDir(assetKey);
            Path audioHlsDir = hlsDir.resolve("a_" + track.getId());
            ffmpegService.transcodeExternalAudio(absAudioPath, durationSeconds, audioHlsDir);
            track.setPlaylistPath(storageService.toRelativePath(audioHlsDir.resolve("index.m3u8")));
            track.setStatus("READY");
            track = audioRepo.save(track);

            syncAssetLanguagesFromTracks(assetKey);
            if (hasReadyQualities(assetKey)) {
                rebuildMasterPlaylist(assetKey);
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
    public List<AudioTrack> setDefaultAudioTrack(String assetKey, Long trackId) {
        ensureAssetExists(assetKey);
        List<AudioTrack> tracks = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
        AudioTrack target = tracks.stream()
                .filter(t -> t.getId().equals(trackId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Audio track not found"));
        for (AudioTrack t : tracks) {
            t.setDefaultTrack(t.getId().equals(target.getId()));
        }
        audioRepo.saveAll(tracks);
        if (hasReadyQualities(assetKey)) {
            rebuildMasterPlaylist(assetKey);
        }
        return audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
    }

    @Transactional
    public void removeAudioTrack(String assetKey, Long trackId) {
        ensureAssetExists(assetKey);
        List<AudioTrack> tracks = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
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

        List<AudioTrack> remaining = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
        if (wasDefault && !remaining.isEmpty()) {
            remaining.get(0).setDefaultTrack(true);
            audioRepo.save(remaining.get(0));
        }
        syncAssetLanguagesFromTracks(assetKey);
        if (hasReadyQualities(assetKey)) {
            rebuildMasterPlaylist(assetKey);
        }
    }

    public SubtitleTrack addSubtitleTrack(
            String assetKey,
            MultipartFile file,
            String languageCode,
            String languageName,
            String displayName,
            boolean makeDefault) {
        ensureAssetExists(assetKey);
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
            clearDefaultSubtitle(assetKey);
        }

        String relPath = storageService.storeSubtitleText(assetKey, normCode, vttContent);
        SubtitleTrack track = new SubtitleTrack();
        track.setMediaId(assetKey);
        track.setLanguageCode(normCode);
        track.setLanguageName(resolvedLangName);
        track.setDisplayName(resolvedDisplayName);
        track.setFilePath(relPath);
        track.setSubtitleFormat(ext);
        track.setDefaultTrack(makeDefault);
        track.setStatus("READY");
        track = subtitleRepo.save(track);

        if (hasReadyQualities(assetKey)) {
            rebuildMasterPlaylist(assetKey);
        }
        return track;
    }

    @Transactional
    public List<SubtitleTrack> setDefaultSubtitleTrack(String assetKey, Long subId) {
        ensureAssetExists(assetKey);
        List<SubtitleTrack> subs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
        SubtitleTrack target = subs.stream()
                .filter(s -> s.getId().equals(subId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subtitle track not found"));
        for (SubtitleTrack s : subs) {
            s.setDefaultTrack(s.getId().equals(target.getId()));
        }
        subtitleRepo.saveAll(subs);
        if (hasReadyQualities(assetKey)) {
            rebuildMasterPlaylist(assetKey);
        }
        return subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
    }

    @Transactional
    public void removeSubtitleTrack(String assetKey, Long subId) {
        ensureAssetExists(assetKey);
        SubtitleTrack target = subtitleRepo.findById(subId)
                .filter(s -> s.getMediaId().equals(assetKey))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subtitle track not found"));
        storageService.deleteRelativePath(target.getFilePath());
        if (target.getPlaylistPath() != null) {
            Path p = storageService.resolveSafe(target.getPlaylistPath());
            storageService.deleteRelativePath(storageService.toRelativePath(p.getParent()));
        }
        subtitleRepo.delete(target);

        if (hasReadyQualities(assetKey)) {
            rebuildMasterPlaylist(assetKey);
        }
    }

    public void rebuildMasterPlaylist(String assetKey) {
        ensureAssetExists(assetKey);
        List<VideoQuality> readyQualities = qualityRepo.findByMediaIdOrderByHeightAsc(assetKey).stream()
                .filter(q -> "READY".equals(q.getStatus()))
                .toList();
        if (readyQualities.isEmpty()) {
            return;
        }

        List<AudioTrack> readyAudios = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey).stream()
                .filter(a -> "READY".equals(a.getStatus()) && a.getPlaylistPath() != null)
                .toList();
        List<SubtitleTrack> subs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);

        Path hlsDir = storageService.resolveMediaHlsDir(assetKey);
        try {
            Files.createDirectories(hlsDir);
            Integer rawDur = resolveAssetDurationSeconds(assetKey);
            int dur = (rawDur != null && rawDur > 0) ? rawDur : 60;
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

            saveMasterPlaylistPath(assetKey, storageService.toRelativePath(masterPath));
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to write HLS playlists");
        }
    }

    public void deleteAllMediaAssets(String assetKey) {
        qualityRepo.deleteByMediaId(assetKey);
        audioRepo.deleteByMediaId(assetKey);
        subtitleRepo.deleteByMediaId(assetKey);
        storageService.deleteMediaDirectory(assetKey);
    }

    private void validateGeneratedOutputs(String assetKey) {
        String masterRel = resolveMasterPlaylistPath(assetKey);
        if (masterRel == null || masterRel.isBlank()) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Master HLS playlist was not generated");
        }
        Path master = storageService.resolveSafe(masterRel);
        if (!Files.exists(master)) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Master HLS playlist file is missing on disk");
        }
        List<VideoQuality> qualities = qualityRepo.findByMediaIdOrderByHeightAsc(assetKey);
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

    private void syncAssetLanguagesFromTracks(String assetKey) {
        if (assetKey.startsWith("ep-") || assetKey.startsWith("sport-")) {
            return;
        }
        MediaItem media = requireMedia(assetKey);
        List<String> langs = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey).stream()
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

    private void ensureAssetExists(String assetKey) {
        if (assetKey.startsWith("ep-")) {
            requireEpisode(parsePrefixedLongId(assetKey, "ep-"));
        } else if (assetKey.startsWith("sport-")) {
            requireSportsEvent(assetKey.substring("sport-".length()));
        } else {
            requireMedia(assetKey);
        }
    }

    private Integer resolveAssetDurationSeconds(String assetKey) {
        if (assetKey.startsWith("ep-")) {
            return requireEpisode(parsePrefixedLongId(assetKey, "ep-")).getDurationSeconds();
        }
        if (assetKey.startsWith("sport-")) {
            return null;
        }
        return requireMedia(assetKey).getDurationSeconds();
    }

    private String resolveMasterPlaylistPath(String assetKey) {
        if (assetKey.startsWith("ep-")) {
            return requireEpisode(parsePrefixedLongId(assetKey, "ep-")).getMasterPlaylistPath();
        }
        if (assetKey.startsWith("sport-")) {
            return requireSportsEvent(assetKey.substring("sport-".length())).getHighlightPlaylistPath();
        }
        return requireMedia(assetKey).getMasterPlaylistPath();
    }

    private void saveMasterPlaylistPath(String assetKey, String masterRelPath) {
        if (assetKey.startsWith("ep-")) {
            Episode ep = requireEpisode(parsePrefixedLongId(assetKey, "ep-"));
            ep.setMasterPlaylistPath(masterRelPath);
            ep.setUpdatedAt(Instant.now());
            episodeRepo.save(ep);
        } else if (assetKey.startsWith("sport-")) {
            SportsEvent ev = requireSportsEvent(assetKey.substring("sport-".length()));
            ev.setHighlightPlaylistPath(masterRelPath);
            sportsRepo.save(ev);
        } else {
            MediaItem media = requireMedia(assetKey);
            media.setMasterPlaylistPath(masterRelPath);
            media.setUpdatedAt(Instant.now());
            mediaRepo.save(media);
        }
    }

    private Long parsePrefixedLongId(String assetKey, String prefix) {
        try {
            return Long.parseLong(assetKey.substring(prefix.length()));
        } catch (NumberFormatException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid asset identifier");
        }
    }

    private void clearDefaultAudio(String assetKey) {
        List<AudioTrack> list = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
        list.forEach(t -> t.setDefaultTrack(false));
        audioRepo.saveAll(list);
    }

    private void clearDefaultSubtitle(String assetKey) {
        List<SubtitleTrack> list = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
        list.forEach(s -> s.setDefaultTrack(false));
        subtitleRepo.saveAll(list);
    }

    private boolean hasReadyQualities(String assetKey) {
        return qualityRepo.findByMediaIdOrderByHeightAsc(assetKey).stream()
                .anyMatch(q -> "READY".equals(q.getStatus()));
    }

    private void updateMovieStatus(String mediaId, String status, int progress, String error) {
        MediaItem media = requireMedia(mediaId);
        media.setProcessingStatus(status);
        media.setProcessingProgress(progress);
        media.setProcessingError(error);
        media.setUpdatedAt(Instant.now());
        mediaRepo.save(media);
    }

    private void updateEpisodeStatus(Long episodeId, String status, int progress, String error) {
        Episode ep = requireEpisode(episodeId);
        ep.setProcessingStatus(status);
        ep.setProcessingProgress(progress);
        ep.setProcessingError(error);
        ep.setUpdatedAt(Instant.now());
        episodeRepo.save(ep);
    }

    private void updateSportsHighlightStatus(String eventId, String status, String playlistPath) {
        SportsEvent ev = requireSportsEvent(eventId);
        ev.setHighlightStatus(status);
        if (playlistPath != null) {
            ev.setHighlightPlaylistPath(playlistPath);
        }
        sportsRepo.save(ev);
    }

    private MediaItem requireMedia(String mediaId) {
        return mediaRepo.findById(mediaId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media item not found"));
    }

    private Episode requireEpisode(Long episodeId) {
        return episodeRepo.findById(episodeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
    }

    private SportsEvent requireSportsEvent(String eventId) {
        return sportsRepo.findById(eventId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Sports event not found"));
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
