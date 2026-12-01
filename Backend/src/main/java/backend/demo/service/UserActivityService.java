package backend.demo.service;

import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.DtoMapper;
import backend.demo.dto.SubscriptionDtos.*;
import backend.demo.entity.*;
import backend.demo.exception.ApiException;
import backend.demo.repository.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserActivityService {

    private static final int PREVIEW_LIMIT_SECONDS = 60;
    private static final long THIRTY_DAYS_MS = 30L * 24 * 60 * 60 * 1000;
    private static final DateTimeFormatter TX_DATE_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.ENGLISH);
    private static final List<String> SUPPORTED_QUALITIES = List.of("480p", "720p", "1080p", "4K");
    private static final List<String> DEFAULT_SUBTITLE_LANGUAGES = List.of("Off", "English", "Hindi", "Telugu");

    private final MediaItemRepository mediaRepo;
    private final UserFavoriteRepository favoriteRepo;
    private final ProfileWatchRecordRepository watchRepo;
    private final MediaRatingRepository ratingRepo;
    private final SubscriptionPlanRepository planRepo;
    private final UserSubscriptionRepository subscriptionRepo;
    private final PaymentTransactionRepository paymentRepo;
    private final UserAccountRepository userRepo;
    private final ActivityLogRepository activityRepo;
    private final LiveChannelRepository channelRepo;
    private final SportsEventRepository sportsRepo;
    private final VideoQualityRepository qualityRepo;
    private final AudioTrackRepository audioRepo;
    private final SubtitleTrackRepository subtitleRepo;
    private final MediaStorageService storageService;

    public UserActivityService(
            MediaItemRepository mediaRepo,
            UserFavoriteRepository favoriteRepo,
            ProfileWatchRecordRepository watchRepo,
            MediaRatingRepository ratingRepo,
            SubscriptionPlanRepository planRepo,
            UserSubscriptionRepository subscriptionRepo,
            PaymentTransactionRepository paymentRepo,
            UserAccountRepository userRepo,
            ActivityLogRepository activityRepo,
            LiveChannelRepository channelRepo,
            SportsEventRepository sportsRepo,
            VideoQualityRepository qualityRepo,
            AudioTrackRepository audioRepo,
            SubtitleTrackRepository subtitleRepo,
            MediaStorageService storageService) {
        this.mediaRepo = mediaRepo;
        this.favoriteRepo = favoriteRepo;
        this.watchRepo = watchRepo;
        this.ratingRepo = ratingRepo;
        this.planRepo = planRepo;
        this.subscriptionRepo = subscriptionRepo;
        this.paymentRepo = paymentRepo;
        this.userRepo = userRepo;
        this.activityRepo = activityRepo;
        this.channelRepo = channelRepo;
        this.sportsRepo = sportsRepo;
        this.qualityRepo = qualityRepo;
        this.audioRepo = audioRepo;
        this.subtitleRepo = subtitleRepo;
        this.storageService = storageService;
    }

    public FavoritesResponse getFavorites(Long userId) {
        List<String> ids = favoriteRepo.findByUserIdOrderByCreatedAtAsc(userId).stream()
                .map(UserFavorite::getMediaId)
                .toList();
        List<MediaResponse> items = ids.stream()
                .map(mediaRepo::findById)
                .flatMap(Optional::stream)
                .filter(MediaItem::isPublished)
                .map(DtoMapper::toMediaResponse)
                .toList();
        return new FavoritesResponse(ids, items);
    }

    @Transactional
    public FavoritesResponse addFavorite(Long userId, String mediaId) {
        ensureMediaExists(mediaId);
        if (!favoriteRepo.existsByUserIdAndMediaId(userId, mediaId)) {
            UserFavorite fav = new UserFavorite();
            fav.setUserId(userId);
            fav.setMediaId(mediaId);
            favoriteRepo.save(fav);
        }
        return getFavorites(userId);
    }

    @Transactional
    public FavoritesResponse removeFavorite(Long userId, String mediaId) {
        favoriteRepo.deleteByUserIdAndMediaId(userId, mediaId);
        return getFavorites(userId);
    }

    @Transactional
    public FavoritesResponse toggleFavorite(Long userId, String mediaId) {
        ensureMediaExists(mediaId);
        Optional<UserFavorite> existing = favoriteRepo.findByUserIdAndMediaId(userId, mediaId);
        if (existing.isPresent()) {
            favoriteRepo.delete(existing.get());
        } else {
            UserFavorite fav = new UserFavorite();
            fav.setUserId(userId);
            fav.setMediaId(mediaId);
            favoriteRepo.save(fav);
        }
        return getFavorites(userId);
    }

    public Map<String, Map<String, Integer>> getWatchCounts(Long userId) {
        Map<String, Map<String, Integer>> result = new LinkedHashMap<>();
        for (ProfileWatchRecord record : watchRepo.findByUserId(userId)) {
            result.computeIfAbsent(record.getProfileId(), k -> new LinkedHashMap<>())
                    .put(record.getMediaId(), record.getWatchCount());
        }
        return result;
    }

    @Transactional
    public PlaybackStateResponse startPlayback(Long userId, StartPlaybackRequest request) {
        if (request.mediaId() == null || request.mediaId().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "mediaId is required");
        }
        MediaItem media = ensureMediaExists(request.mediaId());
        String profileId = resolveProfileId(request.profileId());

        ProfileWatchRecord record = watchRepo
                .findByUserIdAndProfileIdAndMediaId(userId, profileId, media.getId())
                .orElseGet(() -> {
                    ProfileWatchRecord r = new ProfileWatchRecord();
                    r.setUserId(userId);
                    r.setProfileId(profileId);
                    r.setMediaId(media.getId());
                    r.setAudioLanguage(media.getLanguages().isEmpty() ? "English" : media.getLanguages().get(0));
                    return r;
                });

        record.setWatchCount(record.getWatchCount() + 1);
        record.setLastWatchedAt(java.time.Instant.now());
        record = watchRepo.save(record);

        boolean hasSubscription = hasActiveSubscription(userId);
        boolean previewExpired = !hasSubscription && record.getElapsedSeconds() >= PREVIEW_LIMIT_SECONDS;

        return new PlaybackStateResponse(
                media.getId(),
                profileId,
                record.getWatchCount(),
                record.getProgress(),
                record.getElapsedSeconds(),
                record.getQuality(),
                record.getAudioLanguage(),
                record.getSubtitles(),
                hasSubscription,
                PREVIEW_LIMIT_SECONDS,
                previewExpired
        );
    }

    @Transactional
    public PlaybackStateResponse updatePlaybackProgress(
            Long userId, String mediaId, UpdatePlaybackProgressRequest request) {
        MediaItem media = ensureMediaExists(mediaId);
        String profileId = resolveProfileId(request.profileId());

        ProfileWatchRecord record = watchRepo
                .findByUserIdAndProfileIdAndMediaId(userId, profileId, mediaId)
                .orElseGet(() -> {
                    ProfileWatchRecord r = new ProfileWatchRecord();
                    r.setUserId(userId);
                    r.setProfileId(profileId);
                    r.setMediaId(mediaId);
                    r.setAudioLanguage(media.getLanguages().isEmpty() ? "English" : media.getLanguages().get(0));
                    return r;
                });

        if (request.elapsedSeconds() != null) record.setElapsedSeconds(request.elapsedSeconds());
        if (request.progress() != null) record.setProgress(request.progress());
        if (request.quality() != null && !request.quality().isBlank()) record.setQuality(request.quality());
        if (request.audio() != null && !request.audio().isBlank()) record.setAudioLanguage(request.audio());
        if (request.subs() != null && !request.subs().isBlank()) record.setSubtitles(request.subs());
        record.setLastWatchedAt(java.time.Instant.now());
        record = watchRepo.save(record);

        boolean hasSubscription = hasActiveSubscription(userId);
        boolean previewExpired = !hasSubscription && record.getElapsedSeconds() >= PREVIEW_LIMIT_SECONDS;

        return new PlaybackStateResponse(
                mediaId,
                profileId,
                record.getWatchCount(),
                record.getProgress(),
                record.getElapsedSeconds(),
                record.getQuality(),
                record.getAudioLanguage(),
                record.getSubtitles(),
                hasSubscription,
                PREVIEW_LIMIT_SECONDS,
                previewExpired
        );
    }

    public PlaybackStreamResponse getPlaybackStream(
            Long userId, String mediaId, String profileIdParam,
            String qualityParam, String audioParam, String subsParam) {
        MediaItem media = ensureMediaExists(mediaId);
        String profileId = resolveProfileId(profileIdParam);
        ProfileWatchRecord record = (userId != null)
                ? watchRepo.findByUserIdAndProfileIdAndMediaId(userId, profileId, mediaId).orElse(null)
                : null;

        String selectedQuality = resolveQuality(
                media,
                qualityParam != null ? qualityParam : (record != null ? record.getQuality() : null));
        String selectedAudio = resolveAudioLanguage(
                media,
                audioParam != null ? audioParam : (record != null ? record.getAudioLanguage() : null));
        String selectedSubs = resolveSubtitleLanguage(
                media,
                subsParam != null ? subsParam : (record != null ? record.getSubtitles() : null));

        return buildPlaybackStreamResponse(userId, media, profileId, record, selectedQuality, selectedAudio, selectedSubs);
    }

    @Transactional
    public PlaybackStreamResponse updatePlaybackTracks(
            Long userId, String mediaId, UpdatePlaybackTracksRequest request) {
        MediaItem media = ensureMediaExists(mediaId);
        String profileId = resolveProfileId(request != null ? request.profileId() : null);

        ProfileWatchRecord record = null;
        if (userId != null) {
            record = watchRepo
                    .findByUserIdAndProfileIdAndMediaId(userId, profileId, mediaId)
                    .orElseGet(() -> {
                        ProfileWatchRecord r = new ProfileWatchRecord();
                        r.setUserId(userId);
                        r.setProfileId(profileId);
                        r.setMediaId(mediaId);
                        r.setAudioLanguage(media.getLanguages().isEmpty() ? "English" : media.getLanguages().get(0));
                        return r;
                    });

            if (request != null && request.quality() != null && !request.quality().isBlank()) {
                record.setQuality(resolveQuality(media, request.quality()));
            }
            if (request != null && request.audio() != null && !request.audio().isBlank()) {
                record.setAudioLanguage(resolveAudioLanguage(media, request.audio()));
            }
            if (request != null && request.subs() != null && !request.subs().isBlank()) {
                record.setSubtitles(resolveSubtitleLanguage(media, request.subs()));
            }
            record.setLastWatchedAt(java.time.Instant.now());
            record = watchRepo.save(record);
        }

        String selectedQuality = resolveQuality(
                media,
                request != null && request.quality() != null ? request.quality() : (record != null ? record.getQuality() : null));
        String selectedAudio = resolveAudioLanguage(
                media,
                request != null && request.audio() != null ? request.audio() : (record != null ? record.getAudioLanguage() : null));
        String selectedSubs = resolveSubtitleLanguage(
                media,
                request != null && request.subs() != null ? request.subs() : (record != null ? record.getSubtitles() : null));

        return buildPlaybackStreamResponse(userId, media, profileId, record, selectedQuality, selectedAudio, selectedSubs);
    }

    private PlaybackStreamResponse buildPlaybackStreamResponse(
            Long userId, MediaItem media, String profileId, ProfileWatchRecord record,
            String selectedQuality, String selectedAudio, String selectedSubs) {
        boolean hasSubscription = userId != null && hasActiveSubscription(userId);
        int watchCount = record != null ? record.getWatchCount() : 0;
        int progress = record != null ? record.getProgress() : (media.getProgress() != null ? media.getProgress() : 0);
        int elapsed = record != null ? record.getElapsedSeconds() : 0;
        boolean previewExpired = !hasSubscription && elapsed >= PREVIEW_LIMIT_SECONDS;

        List<VideoQuality> readyQualities = qualityRepo.findByMediaIdOrderByHeightAsc(media.getId()).stream()
                .filter(q -> "READY".equals(q.getStatus()))
                .toList();
        List<AudioTrack> readyAudioTracks = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(media.getId()).stream()
                .filter(a -> "READY".equals(a.getStatus()))
                .toList();
        List<SubtitleTrack> readySubTracks = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(media.getId());

        boolean hlsAvailable = media.getMasterPlaylistPath() != null
                && !media.getMasterPlaylistPath().isBlank()
                && "READY".equalsIgnoreCase(media.getProcessingStatus())
                && !readyQualities.isEmpty();
        String masterPlaylistUrl = hlsAvailable ? "/api/playback/" + media.getId() + "/hls/master.m3u8" : null;

        List<PlayerQualityOption> qualityOptionsDto = readyQualities.stream()
                .map(q -> new PlayerQualityOption(
                        q.getId(), q.getQualityLabel(), q.getDisplayLabel(),
                        q.getWidth(), q.getHeight(), q.getBitrateKbps(), q.getCodec(), q.getStatus()))
                .toList();
        List<PlayerAudioOption> audioOptionsDto = readyAudioTracks.stream()
                .map(a -> new PlayerAudioOption(
                        a.getId(), a.getLanguageCode(), a.getLanguageName(), a.getTrackName(),
                        a.getCodec(), a.getChannels(), a.isOriginalTrack(), a.isDefaultTrack(), a.getStatus()))
                .toList();
        List<PlayerSubtitleOption> subOptionsDto = readySubTracks.stream()
                .map(s -> new PlayerSubtitleOption(
                        s.getId(), s.getLanguageCode(), s.getLanguageName(), s.getDisplayName(),
                        s.getSubtitleFormat(), s.isDefaultTrack(),
                        "/api/playback/" + media.getId() + "/subtitles.vtt?lang=" + s.getLanguageCode()))
                .toList();

        List<String> availableQualities;
        QualityStreamInfo qualityInfo;
        if (!readyQualities.isEmpty()) {
            List<String> qList = new ArrayList<>();
            qList.add("Auto");
            readyQualities.forEach(q -> qList.add(q.getQualityLabel()));
            availableQualities = List.copyOf(qList);

            VideoQuality matchedQ = readyQualities.stream()
                    .filter(q -> q.getQualityLabel().equalsIgnoreCase(selectedQuality))
                    .findFirst()
                    .orElse(readyQualities.get(readyQualities.size() - 1));
            String resLabel = "Auto".equalsIgnoreCase(selectedQuality)
                    ? "Adaptive (up to " + matchedQ.getDisplayLabel() + ")"
                    : matchedQ.getWidth() + "x" + matchedQ.getHeight();
            qualityInfo = new QualityStreamInfo(
                    selectedQuality,
                    resLabel,
                    String.format(Locale.US, "%.1f Mbps", matchedQ.getBitrateKbps() / 1000.0),
                    "HLS",
                    masterPlaylistUrl != null ? masterPlaylistUrl : "/api/playback/" + media.getId() + "/hls/master.m3u8"
            );
        } else {
            availableQualities = SUPPORTED_QUALITIES;
            qualityInfo = switch (selectedQuality) {
                case "480p" -> new QualityStreamInfo("480p", "854x480", "1.5 Mbps", "HLS",
                        "/api/playback/" + media.getId() + "/manifest?quality=480p");
                case "720p" -> new QualityStreamInfo("720p", "1280x720", "3.5 Mbps", "HLS",
                        "/api/playback/" + media.getId() + "/manifest?quality=720p");
                case "4K" -> new QualityStreamInfo("4K", "3840x2160", "20 Mbps", "HLS",
                        "/api/playback/" + media.getId() + "/manifest?quality=4K");
                default -> new QualityStreamInfo("1080p", "1920x1080", "8.0 Mbps", "HLS",
                        "/api/playback/" + media.getId() + "/manifest?quality=1080p");
            };
        }

        List<String> availableAudio = !readyAudioTracks.isEmpty()
                ? readyAudioTracks.stream().map(AudioTrack::getTrackName).toList()
                : (media.getLanguages().isEmpty() ? List.of("English") : List.copyOf(media.getLanguages()));
        String codec = (!readyAudioTracks.isEmpty() ? readyAudioTracks.get(0).getCodec().toUpperCase(Locale.ROOT)
                : ("4K".equals(selectedQuality) || "1080p".equals(selectedQuality) ? "Dolby Digital Plus 5.1" : "AAC 2.0"));
        String channels = (!readyAudioTracks.isEmpty() ? readyAudioTracks.get(0).getChannels()
                : (codec.contains("5.1") ? "5.1 Surround" : "Stereo"));
        AudioTrackInfo audioInfo = new AudioTrackInfo(
                selectedAudio,
                codec,
                channels,
                selectedAudio + " · " + channels,
                "/api/playback/" + media.getId() + "/audio?lang=" + selectedAudio
        );

        List<String> availableSubs;
        if (!readySubTracks.isEmpty() || hlsAvailable || media.getSourceFilePath() != null) {
            LinkedHashSet<String> sSet = new LinkedHashSet<>();
            sSet.add("Off");
            readySubTracks.forEach(s -> sSet.add(s.getDisplayName()));
            availableSubs = List.copyOf(sSet);
        } else {
            LinkedHashSet<String> subsSet = new LinkedHashSet<>(DEFAULT_SUBTITLE_LANGUAGES);
            subsSet.addAll(availableAudio);
            availableSubs = List.copyOf(subsSet);
        }

        boolean subsEnabled = !"Off".equalsIgnoreCase(selectedSubs);
        Optional<SubtitleTrack> matchedSubTrack = findMatchingSubtitleTrack(readySubTracks, selectedSubs);
        List<SubtitleCue> cues = subsEnabled && matchedSubTrack.isEmpty()
                ? buildSubtitleCues(media, selectedSubs)
                : List.of();
        SubtitleTrackInfo subtitleInfo = new SubtitleTrackInfo(
                selectedSubs,
                "VTT",
                subsEnabled,
                subsEnabled ? "/api/playback/" + media.getId() + "/subtitles.vtt?lang=" + selectedSubs : null,
                cues
        );

        return new PlaybackStreamResponse(
                media.getId(),
                media.getTitle(),
                profileId,
                watchCount,
                progress,
                elapsed,
                hasSubscription,
                PREVIEW_LIMIT_SECONDS,
                previewExpired,
                hlsAvailable,
                masterPlaylistUrl,
                media.getProcessingStatus() != null ? media.getProcessingStatus() : "READY",
                selectedQuality,
                qualityInfo,
                availableQualities,
                qualityOptionsDto,
                selectedAudio,
                audioInfo,
                availableAudio,
                audioOptionsDto,
                selectedSubs,
                subtitleInfo,
                availableSubs,
                subOptionsDto
        );
    }

    private String resolveQuality(MediaItem media, String quality) {
        List<VideoQuality> readyQualities = qualityRepo.findByMediaIdOrderByHeightAsc(media.getId()).stream()
                .filter(q -> "READY".equals(q.getStatus()))
                .toList();
        if (!readyQualities.isEmpty()) {
            if (quality == null || quality.isBlank() || "Auto".equalsIgnoreCase(quality.trim())) {
                return "Auto";
            }
            return readyQualities.stream()
                    .map(VideoQuality::getQualityLabel)
                    .filter(q -> q.equalsIgnoreCase(quality.trim()))
                    .findFirst()
                    .orElse("Auto");
        }
        if (quality == null || quality.isBlank()) return "1080p";
        return SUPPORTED_QUALITIES.stream()
                .filter(q -> q.equalsIgnoreCase(quality.trim()))
                .findFirst()
                .orElse("1080p");
    }

    private String resolveAudioLanguage(MediaItem media, String audio) {
        List<AudioTrack> readyAudioTracks = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(media.getId()).stream()
                .filter(a -> "READY".equals(a.getStatus()))
                .toList();
        if (!readyAudioTracks.isEmpty()) {
            if (audio != null && !audio.isBlank()) {
                String trimmed = audio.trim();
                Optional<AudioTrack> matched = readyAudioTracks.stream()
                        .filter(a -> a.getTrackName().equalsIgnoreCase(trimmed)
                                || a.getLanguageName().equalsIgnoreCase(trimmed)
                                || a.getLanguageCode().equalsIgnoreCase(trimmed))
                        .findFirst();
                if (matched.isPresent()) return matched.get().getTrackName();
            }
            return readyAudioTracks.stream()
                    .filter(AudioTrack::isDefaultTrack)
                    .findFirst()
                    .orElse(readyAudioTracks.get(0))
                    .getTrackName();
        }
        List<String> languages = media.getLanguages().isEmpty() ? List.of("English") : media.getLanguages();
        if (audio != null && !audio.isBlank()) {
            Optional<String> matched = languages.stream()
                    .filter(l -> l.equalsIgnoreCase(audio.trim()))
                    .findFirst();
            if (matched.isPresent()) return matched.get();
        }
        return languages.get(0);
    }

    private String resolveSubtitleLanguage(MediaItem media, String subs) {
        List<SubtitleTrack> subTracks = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(media.getId());
        if (!subTracks.isEmpty() || media.getSourceFilePath() != null) {
            if (subs == null || subs.isBlank()) {
                return subTracks.stream()
                        .filter(SubtitleTrack::isDefaultTrack)
                        .findFirst()
                        .map(SubtitleTrack::getDisplayName)
                        .orElse("Off");
            }
            if ("Off".equalsIgnoreCase(subs.trim())) return "Off";
            return findMatchingSubtitleTrack(subTracks, subs)
                    .map(SubtitleTrack::getDisplayName)
                    .orElse("Off");
        }
        if (subs == null || subs.isBlank()) return "English";
        if ("Off".equalsIgnoreCase(subs.trim())) return "Off";
        LinkedHashSet<String> all = new LinkedHashSet<>(DEFAULT_SUBTITLE_LANGUAGES);
        all.addAll(media.getLanguages());
        return all.stream()
                .filter(s -> s.equalsIgnoreCase(subs.trim()))
                .findFirst()
                .orElse(subs.trim());
    }

    private Optional<SubtitleTrack> findMatchingSubtitleTrack(List<SubtitleTrack> tracks, String selector) {
        if (tracks == null || tracks.isEmpty() || selector == null || selector.isBlank()) {
            return Optional.empty();
        }
        String trimmed = selector.trim();
        return tracks.stream()
                .filter(s -> s.getDisplayName().equalsIgnoreCase(trimmed)
                        || s.getLanguageName().equalsIgnoreCase(trimmed)
                        || s.getLanguageCode().equalsIgnoreCase(trimmed))
                .findFirst();
    }

    private List<SubtitleCue> buildSubtitleCues(MediaItem media, String language) {
        String title = media.getTitle();
        return switch (language.toLowerCase(Locale.ROOT)) {
            case "telugu" -> List.of(
                new SubtitleCue(0, 6, "[" + title + " — తెలుగు ఆడియో ఉపశీర్షికలు]"),
                new SubtitleCue(6, 15, "ప్రయాణం ఇప్పుడు ప్రారంభమవుతుంది..."),
                new SubtitleCue(15, 30, "ప్రతి నిర్ణయం భవిష్యత్తును మారుస్తుంది."),
                new SubtitleCue(30, 60, "Cineflickలో పూర్తి సినిమాను ఆస్వాదించండి.")
            );
            case "hindi" -> List.of(
                new SubtitleCue(0, 6, "[" + title + " — हिंदी उपशीर्षक]"),
                new SubtitleCue(6, 15, "सफर अब शुरू होता है..."),
                new SubtitleCue(15, 30, "हर फैसला आने वाले कल को बदल देता है।"),
                new SubtitleCue(30, 60, "Cineflick पर पूरा शो देखें।")
            );
            case "tamil" -> List.of(
                new SubtitleCue(0, 6, "[" + title + " — தமிழ் துணைத்தலைப்பு]"),
                new SubtitleCue(6, 15, "பயணம் இப்போது தொடங்குகிறது..."),
                new SubtitleCue(15, 30, "ஒவ்வொரு முடிவும் எதிர்காலத்தை மாற்றும்."),
                new SubtitleCue(30, 60, "Cineflick-இல் தொடர்ந்து பாருங்கள்.")
            );
            case "kannada" -> List.of(
                new SubtitleCue(0, 6, "[" + title + " — ಕನ್ನಡ ಉಪಶೀರ್ಷಿಕೆಗಳು]"),
                new SubtitleCue(6, 15, "ಪ್ರಯಾಣ ಈಗ ಆರಂಭವಾಗುತ್ತದೆ..."),
                new SubtitleCue(15, 30, "ಪ್ರತಿ ನಿರ್ಧಾರವು ಭವಿಷ್ಯವನ್ನು ಬದಲಾಯಿಸುತ್ತದೆ."),
                new SubtitleCue(30, 60, "Cineflick ನಲ್ಲಿ ವೀಕ್ಷಿಸಿ.")
            );
            case "malayalam" -> List.of(
                new SubtitleCue(0, 6, "[" + title + " — മലയാളം സബ്‌ടൈറ്റിലുകൾ]"),
                new SubtitleCue(6, 15, "യാത്ര ഇപ്പോൾ ആരംഭിക്കുന്നു..."),
                new SubtitleCue(15, 30, "ഓരോ തീരുമാനവും ഭാവിയെ മാറ്റുന്നു."),
                new SubtitleCue(30, 60, "Cineflick-ൽ തുടർന്നും കാണുക.")
            );
            default -> List.of(
                new SubtitleCue(0, 6, "[" + title + " — " + language + " Subtitles]"),
                new SubtitleCue(6, 15, "The journey begins right here..."),
                new SubtitleCue(15, 30, "Every choice shapes what comes next."),
                new SubtitleCue(30, 60, "Streaming now on Cineflick.")
            );
        };
    }

    @Transactional
    public MediaRatingResponse rateMedia(Long userId, String mediaId, RateMediaRequest request) {
        ensureMediaExists(mediaId);
        MediaRating rating = ratingRepo.findByUserIdAndMediaId(userId, mediaId)
                .orElseGet(() -> {
                    MediaRating r = new MediaRating();
                    r.setUserId(userId);
                    r.setMediaId(mediaId);
                    return r;
                });
        rating.setRating(request.rating());
        rating.setUpdatedAt(java.time.Instant.now());
        rating = ratingRepo.save(rating);
        return new MediaRatingResponse(mediaId, rating.getRating());
    }

    public MediaRatingResponse getRating(Long userId, String mediaId) {
        int val = ratingRepo.findByUserIdAndMediaId(userId, mediaId)
                .map(MediaRating::getRating)
                .orElse(0);
        return new MediaRatingResponse(mediaId, val);
    }

    public Map<String, Integer> getUserRatings(Long userId) {
        Map<String, Integer> ratings = new LinkedHashMap<>();
        for (MediaRating r : ratingRepo.findByUserId(userId)) {
            ratings.put(r.getMediaId(), r.getRating());
        }
        return ratings;
    }

    public List<PlanResponse> getPlans() {
        return planRepo.findAllByOrderBySortOrderAsc().stream()
                .map(DtoMapper::toPlanResponse)
                .toList();
    }

    public ActiveSubscriptionResponse getCurrentSubscription(Long userId) {
        UserSubscription sub = subscriptionRepo.findByUserId(userId).orElse(null);
        if (sub == null) return null;
        SubscriptionPlan plan = planRepo.findById(sub.getPlanId()).orElse(null);
        return DtoMapper.toActiveSubscriptionResponse(sub, plan);
    }

    @Transactional
    public ActiveSubscriptionResponse activateSubscription(Long userId, ActivateSubscriptionRequest request) {
        UserAccount user = userRepo.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));

        SubscriptionPlan plan = planRepo.findById(request.planId().trim().toLowerCase())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subscription plan not found"));

        String paymentMethod = (request.paymentMethod() != null && !request.paymentMethod().isBlank())
                ? request.paymentMethod().trim()
                : "UPI";

        long expiresAt = System.currentTimeMillis() + THIRTY_DAYS_MS;

        UserSubscription sub = subscriptionRepo.findByUserId(userId).orElseGet(UserSubscription::new);
        sub.setUserId(userId);
        sub.setPlanId(plan.getId());
        sub.setPlanName(plan.getName());
        sub.setPrice(plan.getPrice());
        sub.setPeriod(plan.getPeriod());
        sub.setQuality(plan.getQuality());
        sub.setDevices(plan.getDevices());
        sub.setPaymentMethod(paymentMethod);
        sub.setExpiresAt(expiresAt);
        sub.setActive(true);
        sub = subscriptionRepo.save(sub);

        user.setPlan(plan.getName());
        userRepo.save(user);

        PaymentTransaction tx = new PaymentTransaction();
        tx.setId("CF-" + (1043 + paymentRepo.count()));
        tx.setUserId(userId);
        tx.setCustomer(user.getName());
        tx.setPlan(plan.getName());
        tx.setAmount(plan.getPrice());
        tx.setAmountValue(plan.getPriceAmount());
        tx.setPaymentMethod(paymentMethod);
        tx.setDate(LocalDate.now().format(TX_DATE_FMT));
        tx.setStatus("Paid");
        paymentRepo.save(tx);

        ActivityLog log = new ActivityLog();
        log.setIcon("star");
        log.setLabel("Payment Received");
        log.setSub(plan.getPrice() + " — " + plan.getName() + " Plan");
        log.setTimeLabel("Just now");
        log.setColor("text-amber-400");
        activityRepo.save(log);

        return DtoMapper.toActiveSubscriptionResponse(sub, plan);
    }

    private boolean hasActiveSubscription(Long userId) {
        return subscriptionRepo.findByUserId(userId)
                .map(sub -> sub.isActive() && sub.getExpiresAt() > System.currentTimeMillis())
                .orElse(false);
    }

    public String getWebVttSubtitles(String mediaId, String language) {
        MediaItem media = ensureMediaExists(mediaId);
        List<SubtitleTrack> storedSubs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
        if (!storedSubs.isEmpty()) {
            if ("Off".equalsIgnoreCase(language)) {
                return "WEBVTT\n";
            }
            Optional<SubtitleTrack> match = findMatchingSubtitleTrack(storedSubs, language);
            if (match.isPresent()) {
                return storageService.readText(match.get().getFilePath());
            }
        }
        String resolvedLang = resolveSubtitleLanguage(media, language);
        if ("Off".equalsIgnoreCase(resolvedLang)) {
            return "WEBVTT\n";
        }
        List<SubtitleCue> cues = buildSubtitleCues(media, resolvedLang);
        StringBuilder sb = new StringBuilder("WEBVTT\n\n");
        for (SubtitleCue cue : cues) {
            sb.append(formatVttTime(cue.startSeconds()))
              .append(" --> ")
              .append(formatVttTime(cue.endSeconds()))
              .append("\n")
              .append(cue.text())
              .append("\n\n");
        }
        return sb.toString();
    }

    public Resource loadHlsAsset(String mediaId, String assetPath) {
        MediaItem media = ensureMediaExists(mediaId);
        if (!media.isPublished()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Media title is not published");
        }
        String cleaned = assetPath != null ? assetPath.replace('\\', '/').replaceAll("^/+", "") : "";
        if (cleaned.isBlank() || cleaned.contains("..")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid HLS asset path");
        }
        return storageService.loadAsResource(mediaId + "/hls/" + cleaned);
    }

    public Resource loadPosterAsset(String mediaId, String filename) {
        ensureMediaExists(mediaId);
        if (filename == null || filename.isBlank() || filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid poster filename");
        }
        return storageService.loadAsResource(mediaId + "/poster/" + filename);
    }

    private String formatVttTime(int totalSeconds) {
        int hours = totalSeconds / 3600;
        int minutes = (totalSeconds % 3600) / 60;
        int secs = totalSeconds % 60;
        return String.format("%02d:%02d:%02d.000", hours, minutes, secs);
    }

    private MediaItem ensureMediaExists(String mediaId) {
        Optional<MediaItem> direct = mediaRepo.findById(mediaId);
        if (direct.isPresent()) {
            return direct.get();
        }
        if (mediaId != null && mediaId.startsWith("live-")) {
            try {
                Long channelId = Long.parseLong(mediaId.substring(5));
                Optional<LiveChannel> chOpt = channelRepo.findById(channelId);
                if (chOpt.isPresent()) {
                    LiveChannel ch = chOpt.get();
                    MediaItem m = new MediaItem();
                    m.setId(mediaId);
                    m.setTitle(ch.getName());
                    m.setGenre(ch.getCategory());
                    m.setType("Live TV");
                    m.setDuration("60 min");
                    m.setYear(2026);
                    m.setRating("8.5");
                    m.setLanguages(List.of("English", "Hindi", "Telugu", "Tamil"));
                    return m;
                }
            } catch (NumberFormatException ignored) {
                // fall through to 404
            }
        }
        Optional<SportsEvent> sportOpt = sportsRepo.findById(mediaId);
        if (sportOpt.isPresent()) {
            SportsEvent ev = sportOpt.get();
            MediaItem m = new MediaItem();
            m.setId(mediaId);
            m.setTitle(ev.getTitle());
            m.setGenre(ev.getSport());
            m.setType("Sports");
            m.setDuration("2h 30m");
            m.setYear(2026);
            m.setRating("8.8");
            m.setLanguages(List.of("English", "Hindi", "Telugu", "Tamil"));
            return m;
        }
        throw new ApiException(HttpStatus.NOT_FOUND, "Media title not found");
    }

    private String resolveProfileId(String profileId) {
        return (profileId != null && !profileId.isBlank()) ? profileId.trim() : "Person";
    }
}
