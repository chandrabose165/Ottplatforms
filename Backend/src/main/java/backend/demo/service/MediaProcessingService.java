package backend.demo.service;

import backend.demo.dto.CatalogDtos.AdminAudioTrackItem;
import backend.demo.dto.CatalogDtos.AdminAudioTracksStatusResponse;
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
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.beans.factory.annotation.Qualifier;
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
    private final Executor mediaExecutor;
    private final ConcurrentHashMap<String, ReentrantLock> assetLocks = new ConcurrentHashMap<>();

    public MediaProcessingService(
            MediaItemRepository mediaRepo,
            EpisodeRepository episodeRepo,
            SportsEventRepository sportsRepo,
            VideoQualityRepository qualityRepo,
            AudioTrackRepository audioRepo,
            SubtitleTrackRepository subtitleRepo,
            MediaStorageService storageService,
            FfmpegMediaService ffmpegService,
            @Qualifier("mediaExecutor") Executor mediaExecutor) {
        this.mediaRepo = mediaRepo;
        this.episodeRepo = episodeRepo;
        this.sportsRepo = sportsRepo;
        this.qualityRepo = qualityRepo;
        this.audioRepo = audioRepo;
        this.subtitleRepo = subtitleRepo;
        this.storageService = storageService;
        this.ffmpegService = ffmpegService;
        this.mediaExecutor = mediaExecutor;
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
        List<String> inProgressStatuses = List.of("UPLOADED", "PROCESSING", "TRANSCODING", "GENERATING_HLS");
        for (MediaItem media : mediaRepo.findByProcessingStatusIn(inProgressStatuses)) {
            recoverInterruptedMovie(media);
        }
        for (Episode ep : episodeRepo.findByProcessingStatusIn(inProgressStatuses)) {
            recoverInterruptedEpisode(ep);
        }
        reconcileOriginalEmbeddedAudioLanguages();
    }

    private void reconcileOriginalEmbeddedAudioLanguages() {
        for (MediaItem media : mediaRepo.findAll()) {
            reconcileSingleOriginalAudio(media.getId(), media.getOriginalLanguage(), true);
        }
        for (Episode ep : episodeRepo.findAll()) {
            reconcileSingleOriginalAudio(ep.mediaAssetKey(), ep.getOriginalLanguage(), false);
        }
    }

    private void reconcileSingleOriginalAudio(String assetKey, String originalLanguage, boolean syncMediaLangs) {
        if (originalLanguage == null || originalLanguage.isBlank()
                || "Original".equalsIgnoreCase(originalLanguage.trim())) {
            return;
        }
        List<AudioTrack> activeTracks = audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey);
        List<AudioTrack> embeddedTracks = activeTracks.stream()
                .filter(t -> t.getSourceStreamIndex() != null)
                .toList();
        if (embeddedTracks.size() != 1) {
            return;
        }
        AudioTrack origTrack = embeddedTracks.get(0);
        if (!origTrack.isOriginalTrack()) {
            return;
        }
        String trimmedOrig = originalLanguage.trim();
        String expectedCode = guessCodeFromLanguageName(trimmedOrig, null);
        if (expectedCode == null || expectedCode.isBlank()
                || expectedCode.equalsIgnoreCase(origTrack.getLanguageCode())) {
            return;
        }
        boolean duplicateTargetExists = activeTracks.stream()
                .anyMatch(t -> !t.getId().equals(origTrack.getId())
                        && expectedCode.equalsIgnoreCase(t.getLanguageCode()));
        if (duplicateTargetExists) {
            return;
        }
        String providedName = trimmedOrig.length() <= 3 ? null : trimmedOrig;
        String expectedName = ffmpegService.resolveLanguageName(expectedCode, providedName);
        origTrack.setLanguageCode(expectedCode);
        origTrack.setLanguageName(expectedName);
        origTrack.setTrackName(expectedName + " (Original)");
        audioRepo.save(origTrack);
        if (syncMediaLangs) {
            syncAssetLanguagesFromTracks(assetKey);
        }
        if (hasReadyQualities(assetKey)) {
            try {
                rebuildMasterPlaylist(assetKey);
            } catch (Exception ex) {
                log.warn("Failed to rebuild master playlist after language reconcile for {}", assetKey, ex);
            }
        }
    }

    private void recoverInterruptedMovie(MediaItem media) {
        if (media.getSourceFilePath() == null || media.getSourceFilePath().isBlank()) {
            return;
        }
        try {
            if (!Files.exists(storageService.resolveSafe(media.getSourceFilePath()))) {
                return;
            }
            if (canFinalizeExistingHls(media.getId())) {
                rebuildMasterPlaylist(media.getId());
                syncAssetLanguagesFromTracks(media.getId());
                validateGeneratedOutputs(media.getId());
                updateMovieStatus(media.getId(), "READY", 100, null);
                return;
            }
            String id = media.getId();
            mediaExecutor.execute(() -> processUploadedMovie(id));
        } catch (Exception ex) {
            log.warn("Startup recovery skipped or failed for movie {}", media.getId(), ex);
        }
    }

    private void recoverInterruptedEpisode(Episode ep) {
        if (ep.getSourceFilePath() == null || ep.getSourceFilePath().isBlank()) {
            return;
        }
        String assetKey = ep.mediaAssetKey();
        try {
            if (!Files.exists(storageService.resolveSafe(ep.getSourceFilePath()))) {
                return;
            }
            if (canFinalizeExistingHls(assetKey)) {
                rebuildMasterPlaylist(assetKey);
                validateGeneratedOutputs(assetKey);
                updateEpisodeStatus(ep.getId(), "READY", 100, null);
                return;
            }
            Long epId = ep.getId();
            mediaExecutor.execute(() -> processEpisode(epId));
        } catch (Exception ex) {
            log.warn("Startup recovery skipped or failed for episode {}", ep.getId(), ex);
        }
    }

    private boolean canFinalizeExistingHls(String assetKey) {
        List<VideoQuality> allQualities = qualityRepo.findByMediaIdOrderByHeightAsc(assetKey);
        boolean hasUnfinished = allQualities.stream()
                .anyMatch(q -> "PENDING".equalsIgnoreCase(q.getStatus()) || "TRANSCODING".equalsIgnoreCase(q.getStatus()));
        if (hasUnfinished) {
            return false;
        }
        List<VideoQuality> readyQualities = allQualities.stream()
                .filter(q -> "READY".equals(q.getStatus()) && q.getPlaylistPath() != null)
                .toList();
        if (readyQualities.isEmpty()) {
            return false;
        }
        for (VideoQuality q : readyQualities) {
            try {
                if (!ffmpegService.isValidVodHlsPlaylist(storageService.resolveSafe(q.getPlaylistPath()))) {
                    return false;
                }
            } catch (Exception ex) {
                return false;
            }
        }
        return true;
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

            metadataApplier.apply(probe, generatedThumbUrl);

            saveMasterPlaylistPath(assetKey, null);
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
                    ? originalLanguage.trim()
                    : "Original";
            boolean hasExplicitOrigLang = !"Original".equalsIgnoreCase(origLang);

            Set<String> seenEmbeddedLangs = new HashSet<>();
            for (int i = 0; i < probe.audioStreams().size(); i++) {
                ProbedAudioStream stream = probe.audioStreams().get(i);
                String langCode;
                String langName;
                if (i == 0 && hasExplicitOrigLang
                        && (probe.audioStreams().size() == 1 || "und".equals(stream.languageCode()))) {
                    langCode = guessCodeFromLanguageName(origLang, "en");
                    String providedOrigName = origLang.length() <= 3 ? null : origLang;
                    langName = ffmpegService.resolveLanguageName(langCode, providedOrigName);
                } else {
                    langCode = "und".equals(stream.languageCode())
                            ? guessCodeFromLanguageName(origLang, "en")
                            : stream.languageCode();
                    langName = "Original".equalsIgnoreCase(stream.languageName())
                            ? ffmpegService.resolveLanguageName(langCode, hasExplicitOrigLang ? origLang : null)
                            : stream.languageName();
                }
                if (!seenEmbeddedLangs.add(langCode.toLowerCase(Locale.ROOT))) {
                    // Avoid duplicate active language tracks for the same movie from multi-stream containers
                    continue;
                }

                AudioTrack track = new AudioTrack();
                track.setMediaId(assetKey);
                track.setLanguageCode(langCode);
                track.setLanguageName(langName);
                track.setTrackName(i == 0 ? langName + " (Original)" : langName);
                track.setFilePath("embedded:" + stream.streamIndex());
                track.setCodec("aac");
                track.setChannels(stream.channels());
                track.setDurationSeconds((int) Math.max(1, Math.round(stream.durationSeconds())));
                track.setSourceStreamIndex(stream.streamIndex());
                track.setOriginalTrack(i == 0);
                track.setActive(true);
                boolean anyDefaultExists = audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey)
                        .stream().anyMatch(AudioTrack::isDefaultTrack);
                track.setDefaultTrack(i == 0 && !anyDefaultExists);
                track.setStatus("PROCESSING");
                track = audioRepo.save(track);

                Path audioHlsDir = hlsDir.resolve("a_" + track.getId());
                ffmpegService.transcodeEmbeddedAudio(sourceVideo, stream, audioHlsDir);
                if (!ffmpegService.isValidVodHlsPlaylist(audioHlsDir.resolve("index.m3u8"))) {
                    throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                            "Embedded audio HLS playlist validation failed for " + langName);
                }
                track.setPlaylistPath(storageService.toRelativePath(audioHlsDir.resolve("index.m3u8")));
                track.setStatus("READY");
                audioRepo.save(track);
            }

            for (AudioTrack extAudio : audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey)) {
                if (extAudio.getSourceStreamIndex() == null && extAudio.getFilePath() != null) {
                    Path audioPath = storageService.resolveSafe(extAudio.getFilePath());
                    if (Files.exists(audioPath)) {
                        extAudio.setStatus("PROCESSING");
                        audioRepo.save(extAudio);
                        ProbedAudioStream extProbe = ffmpegService.probeAudio(audioPath);
                        Path audioHlsDir = hlsDir.resolve("a_" + extAudio.getId());
                        ffmpegService.transcodeExternalAudio(audioPath, extProbe, probe.durationSeconds(), audioHlsDir);
                        if (!ffmpegService.isValidVodHlsPlaylist(audioHlsDir.resolve("index.m3u8"))) {
                            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                                    "Dubbed audio HLS playlist validation failed for " + extAudio.getLanguageName());
                        }
                        extAudio.setDurationSeconds((int) Math.max(1, Math.round(extProbe.durationSeconds())));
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
            boolean hasPlayableQuality = false;

            if (totalRungs > 0 && ffmpegService.isVideoCompatibleForCopy(probe)) {
                int nativeIdx = totalRungs - 1;
                VideoQuality nativeVq = qualityEntities.get(nativeIdx);
                QualityRung nativeRung = rungs.get(nativeIdx);
                statusUpdater.update("TRANSCODING", 35, null);
                Path nativeDir = hlsDir.resolve("v_" + nativeRung.label());
                try {
                    ffmpegService.packageVideoCopyRendition(sourceVideo, nativeDir);
                    Path nativePlaylist = nativeDir.resolve("index.m3u8");
                    if (ffmpegService.isValidVodHlsPlaylist(nativePlaylist)) {
                        nativeVq.setPlaylistPath(storageService.toRelativePath(nativePlaylist));
                        nativeVq.setStatus("READY");
                        qualityRepo.save(nativeVq);
                        rebuildMasterPlaylist(assetKey);
                        syncAssetLanguagesFromTracks(assetKey);
                        hasPlayableQuality = true;
                        statusUpdater.update("TRANSCODING", totalRungs == 1 ? 85 : 55, null);
                    }
                } catch (Exception ex) {
                    log.warn("Fast H.264 copy packaging failed for {}, falling back to transcode: {}",
                            assetKey, ex.getMessage());
                    try {
                        storageService.deleteDirectoryRecursively(nativeDir);
                    } catch (IOException ignored) {
                        // ignore cleanup failure
                    }
                }
            }

            for (int i = 0; i < totalRungs; i++) {
                VideoQuality vq = qualityEntities.get(i);
                if ("READY".equals(vq.getStatus())) {
                    continue;
                }
                QualityRung rung = rungs.get(i);
                int basePct = hasPlayableQuality ? 55 : 35;
                int spanPct = hasPlayableQuality ? 30 : 45;
                int progressPct = basePct + (int) Math.round(((double) i / Math.max(1, totalRungs)) * spanPct);
                statusUpdater.update("TRANSCODING", progressPct, null);

                vq.setStatus("TRANSCODING");
                qualityRepo.save(vq);

                Path qualityDir = hlsDir.resolve("v_" + rung.label());
                try {
                    ffmpegService.transcodeVideoRendition(sourceVideo, qualityDir, rung);
                    Path renditionPlaylist = qualityDir.resolve("index.m3u8");
                    if (!ffmpegService.isValidVodHlsPlaylist(renditionPlaylist)) {
                        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                                "Generated HLS playlist invalid for " + rung.label());
                    }
                    vq.setPlaylistPath(storageService.toRelativePath(renditionPlaylist));
                    vq.setStatus("READY");
                    qualityRepo.save(vq);
                    hasPlayableQuality = true;
                    rebuildMasterPlaylist(assetKey);
                    syncAssetLanguagesFromTracks(assetKey);
                } catch (Exception ex) {
                    if (!hasPlayableQuality) {
                        throw ex;
                    }
                    log.warn("Secondary quality {} failed for {} while higher quality is already playable: {}",
                            rung.label(), assetKey, ex.getMessage());
                    vq.setStatus("FAILED");
                    vq.setPlaylistPath(null);
                    qualityRepo.save(vq);
                    try {
                        storageService.deleteDirectoryRecursively(qualityDir);
                    } catch (IOException ignored) {
                        // best-effort cleanup
                    }
                }
            }

            statusUpdater.update("GENERATING_HLS", 90, null);
            rebuildMasterPlaylist(assetKey);
            syncAssetLanguagesFromTracks(assetKey);
            validateGeneratedOutputs(assetKey);

            try {
                Path previewOut = storageService.resolveHeroPreviewOutput(assetKey);
                if (!Files.exists(previewOut)) {
                    ffmpegService.extractHeroPreviewClip(sourceVideo, previewOut, probe.durationSeconds());
                }
            } catch (RuntimeException ignored) {
                // Preview clip failure shouldn't fail ready HLS stream
            }

            try {
                if (!storageService.guestPreviewExists(assetKey)) {
                    Path guestPreviewOut = storageService.resolveGuestPreviewOutput(assetKey);
                    ffmpegService.extractGuestPreviewClip(sourceVideo, guestPreviewOut, probe.durationSeconds());
                }
            } catch (RuntimeException ex) {
                log.warn("Guest preview generation failed for media asset {}", assetKey, ex);
            }

            statusUpdater.update("READY", 100, null);
        } catch (Exception ex) {
            saveMasterPlaylistPath(assetKey, null);
            String err = ex.getMessage() != null ? ex.getMessage() : "Video processing failed";
            if (err.length() > 950) err = err.substring(0, 950);
            log.error("Media processing failed for {}: {}", assetKey, err, ex);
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
        return addDubbedAudioTrack(assetKey, file, languageCode, languageName, trackName, makeDefault, false);
    }

    public AudioTrack addDubbedAudioTrack(
            String assetKey,
            MultipartFile file,
            String languageCode,
            String languageName,
            String trackName,
            boolean makeDefault,
            boolean replaceExisting) {
        ensureAssetExists(assetKey);
        Integer durationSeconds = resolveAssetDurationSeconds(assetKey);
        String normCode = ffmpegService.normalizeLanguageCode(languageCode, "en");
        String resolvedLangName = ffmpegService.resolveLanguageName(normCode, languageName);
        String resolvedTrackName = (trackName != null && !trackName.isBlank())
                ? trackName.trim()
                : resolvedLangName;

        Optional<AudioTrack> existingSameLang = audioRepo.findByMediaIdAndLanguageCodeIgnoreCaseAndActiveTrue(assetKey, normCode);
        if (existingSameLang.isPresent() && !replaceExisting) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "An active audio track for " + resolvedLangName + " (" + normCode
                            + ") already exists for this title. Remove it first or choose replace.");
        }

        String relAudioPath = storageService.storeAudioSource(assetKey, normCode, file);
        Path absAudioPath = storageService.resolveSafe(relAudioPath);

        ProbedAudioStream probed;
        try {
            probed = ffmpegService.probeAudio(absAudioPath);
            ffmpegService.validateAudioDurationSync(probed.durationSeconds(), durationSeconds);
        } catch (RuntimeException ex) {
            storageService.deleteRelativePath(relAudioPath);
            throw ex;
        }

        if (existingSameLang.isPresent() && replaceExisting) {
            removeAudioTrack(assetKey, existingSameLang.get().getId());
        }

        if (makeDefault) {
            clearDefaultAudio(assetKey);
        }

        boolean hasAnyAudio = !audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey).isEmpty();
        AudioTrack track = new AudioTrack();
        track.setMediaId(assetKey);
        track.setLanguageCode(normCode);
        track.setLanguageName(resolvedLangName);
        track.setTrackName(resolvedTrackName);
        track.setFilePath(relAudioPath);
        track.setCodec("aac");
        track.setChannels(probed.channels());
        track.setDurationSeconds((int) Math.max(1, Math.round(probed.durationSeconds())));
        track.setOriginalTrack(false);
        track.setActive(true);
        track.setDefaultTrack(makeDefault || !hasAnyAudio);
        track.setStatus("UPLOADED");
        track = audioRepo.save(track);

        Long trackId = track.getId();
        mediaExecutor.execute(() -> processExternalAudioTrack(assetKey, trackId, absAudioPath, probed, durationSeconds));
        return track;
    }

    public void processExternalAudioTrack(
            String assetKey,
            Long trackId,
            Path absAudioPath,
            ProbedAudioStream probed,
            Integer durationSeconds) {
        ReentrantLock lock = assetLocks.computeIfAbsent(assetKey, k -> new ReentrantLock());
        lock.lock();
        Path audioHlsDir = null;
        try {
            AudioTrack track = audioRepo.findById(trackId).orElse(null);
            if (track == null || !track.isActive()) {
                return;
            }
            track.setStatus("PROCESSING");
            track.setErrorMessage(null);
            track = audioRepo.save(track);

            Path hlsDir = storageService.resolveMediaHlsDir(assetKey);
            audioHlsDir = hlsDir.resolve("a_" + track.getId());
            storageService.deleteDirectoryRecursively(audioHlsDir);
            ffmpegService.transcodeExternalAudio(absAudioPath, probed, durationSeconds, audioHlsDir);

            Path playlistPath = audioHlsDir.resolve("index.m3u8");
            if (!ffmpegService.isValidVodHlsPlaylist(playlistPath)) {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Generated audio HLS playlist is invalid or missing segments");
            }

            track.setPlaylistPath(storageService.toRelativePath(playlistPath));
            track.setStatus("READY");
            track.setErrorMessage(null);
            audioRepo.save(track);

            syncAssetLanguagesFromTracks(assetKey);
            if (hasReadyQualities(assetKey)) {
                rebuildMasterPlaylist(assetKey);
            }
        } catch (Exception ex) {
            log.error("Audio track processing failed for {} track {}", assetKey, trackId, ex);
            if (audioHlsDir != null) {
                try {
                    storageService.deleteDirectoryRecursively(audioHlsDir);
                } catch (IOException ignored) {
                    // best effort cleanup
                }
            }
            audioRepo.findById(trackId).ifPresent(t -> {
                t.setStatus("FAILED");
                String msg = ex.getMessage() != null ? ex.getMessage() : "Audio processing failed";
                t.setErrorMessage(msg.length() > 480 ? msg.substring(0, 480) : msg);
                t.setPlaylistPath(null);
                audioRepo.save(t);
            });
        } finally {
            lock.unlock();
        }
    }

    @Transactional
    public List<AudioTrack> setDefaultAudioTrack(String assetKey, Long trackId) {
        ensureAssetExists(assetKey);
        List<AudioTrack> tracks = audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey);
        AudioTrack target = tracks.stream()
                .filter(t -> t.getId().equals(trackId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Audio track not found"));
        if (!target.isReadyForPlayback()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Audio track must finish processing before it can be set as default");
        }
        for (AudioTrack t : tracks) {
            t.setDefaultTrack(t.getId().equals(target.getId()));
        }
        audioRepo.saveAll(tracks);
        if (hasReadyQualities(assetKey)) {
            rebuildMasterPlaylist(assetKey);
        }
        return audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey);
    }

    public AudioTrack updateOrReplaceAudioTrack(
            String assetKey,
            Long trackId,
            MultipartFile file,
            String languageCode,
            String languageName,
            String trackName,
            Boolean defaultTrack) {
        ensureAssetExists(assetKey);
        AudioTrack target = audioRepo.findById(trackId)
                .filter(t -> t.getMediaId().equals(assetKey) && t.isActive())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Audio track not found for this movie"));

        String nextCode = (languageCode != null && !languageCode.isBlank())
                ? ffmpegService.normalizeLanguageCode(languageCode, target.getLanguageCode())
                : target.getLanguageCode();
        String nextLangName = (languageName != null && !languageName.isBlank())
                ? ffmpegService.resolveLanguageName(nextCode, languageName)
                : (languageCode != null && !languageCode.isBlank()
                        ? ffmpegService.resolveLanguageName(nextCode, null)
                        : target.getLanguageName());
        String nextTrackName = (trackName != null && !trackName.isBlank())
                ? trackName.trim()
                : ((languageCode != null && !languageCode.isBlank()) ? nextLangName : target.getTrackName());

        final Long existingTrackId = target.getId();
        if (!nextCode.equalsIgnoreCase(target.getLanguageCode())) {
            boolean duplicateExists = audioRepo.findByMediaIdAndLanguageCodeIgnoreCaseAndActiveTrue(assetKey, nextCode)
                    .filter(other -> !other.getId().equals(existingTrackId))
                    .isPresent();
            if (duplicateExists) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Another active audio track for " + nextLangName + " (" + nextCode + ") already exists");
            }
        }

        Integer durationSeconds = resolveAssetDurationSeconds(assetKey);
        if (file != null && !file.isEmpty()) {
            String relAudioPath = storageService.storeAudioSource(assetKey, nextCode, file);
            Path absAudioPath = storageService.resolveSafe(relAudioPath);
            ProbedAudioStream probed;
            try {
                probed = ffmpegService.probeAudio(absAudioPath);
                ffmpegService.validateAudioDurationSync(probed.durationSeconds(), durationSeconds);
            } catch (RuntimeException ex) {
                storageService.deleteRelativePath(relAudioPath);
                throw ex;
            }

            if (target.getSourceStreamIndex() == null && target.getFilePath() != null
                    && !target.getFilePath().equals(resolveSourceVideoPath(assetKey))) {
                storageService.deleteRelativePath(target.getFilePath());
            }
            if (target.getPlaylistPath() != null) {
                Path p = storageService.resolveSafe(target.getPlaylistPath());
                storageService.deleteRelativePath(storageService.toRelativePath(p.getParent()));
            }

            if (Boolean.TRUE.equals(defaultTrack)) {
                clearDefaultAudio(assetKey);
                target.setDefaultTrack(true);
            }
            target.setLanguageCode(nextCode);
            target.setLanguageName(nextLangName);
            target.setTrackName(nextTrackName);
            target.setFilePath(relAudioPath);
            target.setSourceStreamIndex(null);
            target.setOriginalTrack(false);
            target.setPlaylistPath(null);
            target.setCodec("aac");
            target.setChannels(probed.channels());
            target.setDurationSeconds((int) Math.max(1, Math.round(probed.durationSeconds())));
            target.setStatus("UPLOADED");
            target.setErrorMessage(null);
            AudioTrack saved = audioRepo.save(target);

            Long savedId = saved.getId();
            mediaExecutor.execute(() -> processExternalAudioTrack(assetKey, savedId, absAudioPath, probed, durationSeconds));
            return saved;
        }

        if (Boolean.TRUE.equals(defaultTrack)) {
            if (!target.isReadyForPlayback()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Audio track must finish processing before it can be set as default");
            }
            clearDefaultAudio(assetKey);
            target.setDefaultTrack(true);
        }
        target.setLanguageCode(nextCode);
        target.setLanguageName(nextLangName);
        target.setTrackName(nextTrackName);
        AudioTrack saved = audioRepo.save(target);

        syncAssetLanguagesFromTracks(assetKey);
        if (hasReadyQualities(assetKey)) {
            rebuildMasterPlaylist(assetKey);
        }
        return saved;
    }

    public AudioTrack retryAudioTrack(String assetKey, Long trackId) {
        ensureAssetExists(assetKey);
        AudioTrack target = audioRepo.findById(trackId)
                .filter(t -> t.getMediaId().equals(assetKey) && t.isActive())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Audio track not found for this movie"));

        if (target.getSourceStreamIndex() != null) {
            if (!assetKey.startsWith("ep-") && !assetKey.startsWith("sport-")) {
                updateMovieStatus(assetKey, "UPLOADED", 10, null);
                mediaExecutor.execute(() -> processUploadedMovie(assetKey));
            }
            return target;
        }

        if (target.getFilePath() == null || target.getFilePath().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No stored audio file is available to retry");
        }
        Path absAudioPath = storageService.resolveSafe(target.getFilePath());
        if (!Files.exists(absAudioPath)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Stored audio file is missing on disk");
        }
        Integer durationSeconds = resolveAssetDurationSeconds(assetKey);
        ProbedAudioStream probed = ffmpegService.probeAudio(absAudioPath);
        ffmpegService.validateAudioDurationSync(probed.durationSeconds(), durationSeconds);

        target.setStatus("UPLOADED");
        target.setErrorMessage(null);
        target.setPlaylistPath(null);
        target = audioRepo.save(target);

        Long savedId = target.getId();
        mediaExecutor.execute(() -> processExternalAudioTrack(assetKey, savedId, absAudioPath, probed, durationSeconds));
        return target;
    }

    public List<AdminAudioTrackItem> getAdminAudioTracks(String assetKey) {
        ensureAssetExists(assetKey);
        return audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey).stream()
                .map(a -> toAdminAudioTrackItem(assetKey, a))
                .toList();
    }

    public AdminAudioTracksStatusResponse getAdminAudioTracksStatus(String assetKey) {
        ensureAssetExists(assetKey);
        List<AdminAudioTrackItem> tracks = getAdminAudioTracks(assetKey);
        int ready = (int) tracks.stream().filter(t -> "READY".equalsIgnoreCase(t.processingStatus())).count();
        int failed = (int) tracks.stream().filter(t -> "FAILED".equalsIgnoreCase(t.processingStatus())).count();
        int processing = tracks.size() - ready - failed;
        List<String> availableLangs = tracks.stream()
                .filter(t -> "READY".equalsIgnoreCase(t.processingStatus()))
                .map(AdminAudioTrackItem::languageName)
                .distinct()
                .toList();
        return new AdminAudioTracksStatusResponse(
                assetKey,
                resolveAssetProcessingStatus(assetKey),
                tracks.size(),
                ready,
                processing,
                failed,
                availableLangs,
                tracks
        );
    }

    private AdminAudioTrackItem toAdminAudioTrackItem(String assetKey, AudioTrack a) {
        String hlsPrefix = assetKey.startsWith("ep-")
                ? "/api/episodes/" + assetKey.substring(3) + "/hls/"
                : "/api/playback/" + assetKey + "/hls/";
        String manifestRef = a.isReadyForPlayback()
                ? hlsPrefix + "a_" + a.getId() + "/index.m3u8"
                : null;
        return new AdminAudioTrackItem(
                a.getId(),
                a.getMediaId(),
                a.getLanguageCode(),
                a.getLanguageName(),
                a.getTrackName(),
                a.getCodec(),
                a.getChannels(),
                a.getDurationSeconds(),
                a.isDefaultTrack(),
                a.isOriginalTrack(),
                a.getStatus(),
                a.getErrorMessage(),
                manifestRef,
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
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
        String movieSourcePath = resolveSourceVideoPath(assetKey);
        if (target.getSourceStreamIndex() == null
                && target.getFilePath() != null
                && !target.getFilePath().equals(movieSourcePath)) {
            storageService.deleteRelativePath(target.getFilePath());
        }
        if (target.getPlaylistPath() != null) {
            Path p = storageService.resolveSafe(target.getPlaylistPath());
            storageService.deleteRelativePath(storageService.toRelativePath(p.getParent()));
        }
        audioRepo.delete(target);

        List<AudioTrack> remaining = audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey);
        if (wasDefault && !remaining.isEmpty()) {
            AudioTrack nextDefault = remaining.stream()
                    .filter(AudioTrack::isReadyForPlayback)
                    .findFirst()
                    .orElse(remaining.get(0));
            nextDefault.setDefaultTrack(true);
            audioRepo.save(nextDefault);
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

        List<AudioTrack> readyAudios = audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey).stream()
                .filter(AudioTrack::isReadyForPlayback)
                .filter(a -> {
                    try {
                        return ffmpegService.isValidVodHlsPlaylist(storageService.resolveSafe(a.getPlaylistPath()));
                    } catch (Exception ex) {
                        return false;
                    }
                })
                .toList();
        List<SubtitleTrack> subs = subtitleRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey);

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
            Path tmpMasterPath = hlsDir.resolve("master.m3u8.tmp");
            Files.writeString(tmpMasterPath, master, StandardCharsets.UTF_8);
            try {
                Files.move(tmpMasterPath, masterPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicEx) {
                Files.move(tmpMasterPath, masterPath, StandardCopyOption.REPLACE_EXISTING);
            }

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
                if (!ffmpegService.isValidVodHlsPlaylist(qp)) {
                    throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                            "Rendition playlist invalid or missing segments for " + q.getQualityLabel());
                }
            }
        }
        try {
            String masterText = Files.readString(master, StandardCharsets.UTF_8);
            if (!masterText.contains("#EXTM3U") || !masterText.contains("#EXT-X-STREAM-INF")) {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Master HLS playlist is incomplete");
            }
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to verify master HLS playlist");
        }
    }

    private void syncAssetLanguagesFromTracks(String assetKey) {
        if (assetKey.startsWith("ep-") || assetKey.startsWith("sport-")) {
            return;
        }
        MediaItem media = requireMedia(assetKey);
        List<String> langs = audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey).stream()
                .filter(AudioTrack::isReadyForPlayback)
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

    private String resolveSourceVideoPath(String assetKey) {
        if (assetKey.startsWith("ep-")) {
            return requireEpisode(parsePrefixedLongId(assetKey, "ep-")).getSourceFilePath();
        }
        if (assetKey.startsWith("sport-")) {
            return null;
        }
        return requireMedia(assetKey).getSourceFilePath();
    }

    private String resolveAssetProcessingStatus(String assetKey) {
        if (assetKey.startsWith("ep-")) {
            String st = requireEpisode(parsePrefixedLongId(assetKey, "ep-")).getProcessingStatus();
            return st != null ? st : "READY";
        }
        if (assetKey.startsWith("sport-")) {
            String st = requireSportsEvent(assetKey.substring("sport-".length())).getHighlightStatus();
            return st != null ? st : "READY";
        }
        String st = requireMedia(assetKey).getProcessingStatus();
        return st != null ? st : "READY";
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
