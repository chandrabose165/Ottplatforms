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

    private final MediaItemRepository mediaRepo;
    private final EpisodeRepository episodeRepo;
    private final SeasonRepository seasonRepo;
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
    private final ParentalPolicyService parentalPolicy;
    private final PaymentService paymentService;

    public UserActivityService(
            MediaItemRepository mediaRepo,
            EpisodeRepository episodeRepo,
            SeasonRepository seasonRepo,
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
            MediaStorageService storageService,
            ParentalPolicyService parentalPolicy,
            PaymentService paymentService) {
        this.mediaRepo = mediaRepo;
        this.episodeRepo = episodeRepo;
        this.seasonRepo = seasonRepo;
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
        this.parentalPolicy = parentalPolicy;
        this.paymentService = paymentService;
    }

    public FavoritesResponse getFavorites(Long userId) {
        List<String> ids = favoriteRepo.findByUserIdOrderByCreatedAtAsc(userId).stream()
                .map(UserFavorite::getMediaId)
                .toList();
        List<MediaResponse> items = ids.stream()
                .map(mediaRepo::findById)
                .flatMap(Optional::stream)
                .filter(MediaItem::isAvailableToUsers)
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
        enforceParentalIfRealMedia(media, userId, profileId);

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

        boolean hasSubscription = hasEntitledAccess(userId, media);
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
        enforceParentalIfRealMedia(media, userId, profileId);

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

        boolean hasSubscription = hasEntitledAccess(userId, media);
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
        enforceParentalIfRealMedia(media, userId, profileId);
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
        enforceParentalIfRealMedia(media, userId, profileId);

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
        boolean isAdmin = isAdminUser(userId);
        boolean accessGranted = isLiveOrSportsPseudoMedia(media) || paymentService.hasMediaAccess(userId, media, isAdmin);
        boolean hasSubscription = (userId != null && hasActiveSubscription(userId)) || (accessGranted && !"FREE".equalsIgnoreCase(media.getAccessTier()));
        boolean requiresPayment = !accessGranted;
        int watchCount = record != null ? record.getWatchCount() : 0;
        int progress = record != null ? record.getProgress() : (media.getProgress() != null ? media.getProgress() : 0);
        int elapsed = record != null ? record.getElapsedSeconds() : 0;
        boolean previewExpired = !hasSubscription && !accessGranted && elapsed >= PREVIEW_LIMIT_SECONDS;

        List<VideoQuality> readyQualities = qualityRepo.findByMediaIdOrderByHeightAsc(media.getId()).stream()
                .filter(q -> "READY".equals(q.getStatus()))
                .toList();
        List<AudioTrack> readyAudioTracks = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(media.getId()).stream()
                .filter(a -> "READY".equals(a.getStatus()))
                .toList();
        List<SubtitleTrack> readySubTracks = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(media.getId());

        boolean hlsAvailable = accessGranted
                && media.getMasterPlaylistPath() != null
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
        QualityStreamInfo qualityInfo = null;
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
            availableQualities = List.of();
        }

        List<String> availableAudio = !readyAudioTracks.isEmpty()
                ? readyAudioTracks.stream().map(AudioTrack::getTrackName).toList()
                : List.copyOf(media.getLanguages());
        AudioTrackInfo audioInfo = !readyAudioTracks.isEmpty()
                ? new AudioTrackInfo(
                        selectedAudio,
                        readyAudioTracks.get(0).getCodec().toUpperCase(Locale.ROOT),
                        readyAudioTracks.get(0).getChannels(),
                        selectedAudio + " · " + readyAudioTracks.get(0).getChannels(),
                        masterPlaylistUrl)
                : null;

        LinkedHashSet<String> sSet = new LinkedHashSet<>();
        sSet.add("Off");
        readySubTracks.forEach(s -> sSet.add(s.getDisplayName()));
        List<String> availableSubs = List.copyOf(sSet);

        Optional<SubtitleTrack> matchedSubTrack = findMatchingSubtitleTrack(readySubTracks, selectedSubs);
        boolean subsEnabled = !"Off".equalsIgnoreCase(selectedSubs) && matchedSubTrack.isPresent();
        SubtitleTrackInfo subtitleInfo = new SubtitleTrackInfo(
                subsEnabled ? matchedSubTrack.get().getDisplayName() : "Off",
                "VTT",
                subsEnabled,
                subsEnabled ? "/api/playback/" + media.getId() + "/subtitles.vtt?lang=" + matchedSubTrack.get().getLanguageCode() : null,
                List.of()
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
                subOptionsDto,
                accessGranted,
                requiresPayment,
                media.getAccessTier() != null ? media.getAccessTier() : "FREE",
                media.getPurchasePrice(),
                media.getRentalPrice(),
                media.getRentalHours(),
                media.getDurationSeconds(),
                media.getIntroStartSeconds(),
                media.getIntroEndSeconds(),
                media.getRecapStartSeconds(),
                media.getRecapEndSeconds(),
                media.getCreditsStartSeconds()
        );
    }

    private String resolveQuality(MediaItem media, String quality) {
        List<VideoQuality> readyQualities = qualityRepo.findByMediaIdOrderByHeightAsc(media.getId()).stream()
                .filter(q -> "READY".equals(q.getStatus()))
                .toList();
        if (readyQualities.isEmpty()) {
            return "Auto";
        }
        if (quality == null || quality.isBlank() || "Auto".equalsIgnoreCase(quality.trim())) {
            return "Auto";
        }
        return readyQualities.stream()
                .map(VideoQuality::getQualityLabel)
                .filter(q -> q.equalsIgnoreCase(quality.trim()))
                .findFirst()
                .orElse("Auto");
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
        if (subTracks.isEmpty()) {
            return "Off";
        }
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
        return paymentService.getCurrentSubscription(userId);
    }

    private boolean hasActiveSubscription(Long userId) {
        return paymentService.hasActiveSubscription(userId);
    }

    private boolean hasEntitledAccess(Long userId, MediaItem media) {
        return isLiveOrSportsPseudoMedia(media)
                || paymentService.hasMediaAccess(userId, media, isAdminUser(userId))
                || hasActiveSubscription(userId);
    }

    private boolean isAdminUser(Long userId) {
        if (userId == null) return false;
        return userRepo.findById(userId)
                .map(u -> "ADMIN".equalsIgnoreCase(u.getRole()))
                .orElse(false);
    }

    private boolean isLiveOrSportsPseudoMedia(MediaItem media) {
        if (media == null || media.getId() == null) return false;
        return media.getId().startsWith("live-") || sportsRepo.existsById(media.getId());
    }

    public String getWebVttSubtitles(String mediaId, String language) {
        ensureMediaExists(mediaId);
        List<SubtitleTrack> storedSubs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(mediaId);
        if (storedSubs.isEmpty() || "Off".equalsIgnoreCase(language)) {
            return "WEBVTT\n";
        }
        Optional<SubtitleTrack> match = findMatchingSubtitleTrack(storedSubs, language);
        return match.map(s -> storageService.readText(s.getFilePath())).orElse("WEBVTT\n");
    }

    @Transactional
    public PlaybackStateResponse updateEpisodeProgress(
            Long userId, Long episodeId, UpdatePlaybackProgressRequest request) {
        Episode ep = episodeRepo.findById(episodeId)
                .filter(Episode::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
        MediaItem series = mediaRepo.findById(ep.getSeriesId())
                .filter(MediaItem::isAvailableToUsers)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Series not found"));
        String profileId = resolveProfileId(request != null ? request.profileId() : null);
        parentalPolicy.enforceAllowedForPlayback(series, userId, profileId);

        String assetKey = ep.mediaAssetKey();
        ProfileWatchRecord record = watchRepo
                .findByUserIdAndProfileIdAndMediaId(userId, profileId, assetKey)
                .orElseGet(() -> {
                    ProfileWatchRecord r = new ProfileWatchRecord();
                    r.setUserId(userId);
                    r.setProfileId(profileId);
                    r.setMediaId(assetKey);
                    r.setAudioLanguage(ep.getOriginalLanguage() != null ? ep.getOriginalLanguage() : "English");
                    return r;
                });
        if (record.getWatchCount() == 0) {
            record.setWatchCount(1);
        }
        if (request != null) {
            if (request.elapsedSeconds() != null) record.setElapsedSeconds(request.elapsedSeconds());
            if (request.progress() != null) record.setProgress(request.progress());
            if (request.quality() != null && !request.quality().isBlank()) record.setQuality(request.quality());
            if (request.audio() != null && !request.audio().isBlank()) record.setAudioLanguage(request.audio());
            if (request.subs() != null && !request.subs().isBlank()) record.setSubtitles(request.subs());
        }
        record.setLastWatchedAt(java.time.Instant.now());
        record = watchRepo.save(record);

        boolean hasSubscription = hasEntitledAccess(userId, series);
        return new PlaybackStateResponse(
                assetKey,
                profileId,
                record.getWatchCount(),
                record.getProgress(),
                record.getElapsedSeconds(),
                record.getQuality(),
                record.getAudioLanguage(),
                record.getSubtitles(),
                hasSubscription,
                PREVIEW_LIMIT_SECONDS,
                false
        );
    }

    @Transactional
    public void updateEpisodeTracks(Long userId, Long episodeId, UpdatePlaybackTracksRequest request) {
        if (userId == null || request == null) {
            return;
        }
        Episode ep = episodeRepo.findById(episodeId)
                .filter(Episode::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
        MediaItem series = mediaRepo.findById(ep.getSeriesId())
                .filter(MediaItem::isAvailableToUsers)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Series not found"));
        String profileId = resolveProfileId(request.profileId());
        parentalPolicy.enforceAllowedForPlayback(series, userId, profileId);

        String assetKey = ep.mediaAssetKey();
        ProfileWatchRecord record = watchRepo
                .findByUserIdAndProfileIdAndMediaId(userId, profileId, assetKey)
                .orElseGet(() -> {
                    ProfileWatchRecord r = new ProfileWatchRecord();
                    r.setUserId(userId);
                    r.setProfileId(profileId);
                    r.setMediaId(assetKey);
                    r.setAudioLanguage(ep.getOriginalLanguage() != null ? ep.getOriginalLanguage() : "English");
                    return r;
                });

        if (request.quality() != null && !request.quality().isBlank()) {
            record.setQuality(request.quality().trim());
        }
        if (request.audio() != null && !request.audio().isBlank()) {
            record.setAudioLanguage(request.audio().trim());
        }
        if (request.subs() != null && !request.subs().isBlank()) {
            record.setSubtitles(request.subs().trim());
        }
        record.setLastWatchedAt(java.time.Instant.now());
        watchRepo.save(record);
    }

    public String getEpisodeWebVttSubtitles(Long episodeId, String language) {
        Episode ep = episodeRepo.findById(episodeId)
                .filter(Episode::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
        String assetKey = ep.mediaAssetKey();
        List<SubtitleTrack> storedSubs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey);
        if ("Off".equalsIgnoreCase(language) || storedSubs.isEmpty()) {
            return "WEBVTT\n";
        }
        Optional<SubtitleTrack> match = findMatchingSubtitleTrack(storedSubs, language);
        return match.map(s -> storageService.readText(s.getFilePath())).orElse("WEBVTT\n");
    }

    public Resource loadHlsAsset(String assetKey, String assetPath) {
        return loadHlsAsset(assetKey, assetPath, null, false);
    }

    public Resource loadHlsAsset(String assetKey, String assetPath, boolean isAdmin) {
        return loadHlsAsset(assetKey, assetPath, null, isAdmin);
    }

    public Resource loadHlsAsset(String assetKey, String assetPath, Long userId, boolean isAdmin) {
        if (assetKey != null && assetKey.startsWith("ep-")) {
            Long epId;
            try {
                epId = Long.parseLong(assetKey.substring(3));
            } catch (NumberFormatException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid episode identifier");
            }
            Episode ep = episodeRepo.findById(epId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
            Season season = seasonRepo.findById(ep.getSeasonId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Season not found"));
            MediaItem series = mediaRepo.findById(ep.getSeriesId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Series not found"));
            if (!isAdmin && (!ep.isPublished() || !season.isPublished() || !series.isAvailableToUsers())) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Episode is not published");
            }
            if (!paymentService.hasMediaAccess(userId, series, isAdmin)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Active subscription or purchase required to stream this premium series");
            }
        } else if (assetKey != null && assetKey.startsWith("sport-")) {
            String eventId = assetKey.substring("sport-".length());
            SportsEvent ev = sportsRepo.findById(eventId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Sports match not found"));
            if (!isAdmin && !ev.isPublished()) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Sports match is not published");
            }
        } else {
            MediaItem media = ensureMediaExists(assetKey);
            if (!isAdmin && !media.isAvailableToUsers()) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Media title is not published");
            }
            if (!isLiveOrSportsPseudoMedia(media) && !paymentService.hasMediaAccess(userId, media, isAdmin)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Active subscription or purchase required to stream this premium title");
            }
        }
        String cleaned = assetPath != null ? assetPath.replace('\\', '/').replaceAll("^/+", "") : "";
        if (cleaned.isBlank() || cleaned.contains("..")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid HLS asset path");
        }
        return storageService.loadAsResource(assetKey + "/hls/" + cleaned);
    }

    public Resource loadGuestPreviewAsset(String assetKey, Long userId) {
        if (assetKey != null && assetKey.startsWith("ep-")) {
            long episodeId;
            try {
                episodeId = Long.parseLong(assetKey.substring(3));
            } catch (NumberFormatException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid episode identifier");
            }
            Episode episode = episodeRepo.findById(episodeId)
                    .filter(Episode::isPublished)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
            Season season = seasonRepo.findById(episode.getSeasonId())
                    .filter(Season::isPublished)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Season not found"));
            MediaItem series = mediaRepo.findById(episode.getSeriesId())
                    .filter(MediaItem::isAvailableToUsers)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Series not found"));
            if (!paymentService.hasMediaAccess(userId, series, isAdminUser(userId))) {
                throw new ApiException(userId == null ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN,
                        "Subscription or purchase required to preview this series");
            }
        } else {
            MediaItem media = ensureMediaExists(assetKey);
            if (!media.isAvailableToUsers()) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Media title is not published");
            }
            if (!paymentService.hasMediaAccess(userId, media, isAdminUser(userId))) {
                throw new ApiException(userId == null ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN,
                        "Subscription or purchase required to preview this title");
            }
        }
        return storageService.loadAsResource(assetKey + "/preview/guest_preview.mp4");
    }

    public Resource loadPosterAsset(String mediaId, String filename) {
        return loadMediaAsset(mediaId, "poster", filename);
    }

    public Resource loadMediaAsset(String assetKey, String kind, String filename) {
        if (assetKey == null || assetKey.isBlank() || assetKey.contains("..") || assetKey.contains("/") || assetKey.contains("\\")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid asset identifier");
        }
        if (kind == null || (!"poster".equals(kind) && !"backdrop".equals(kind) && !"trailer".equals(kind)
                && !"preview".equals(kind) && !"thumbnail".equals(kind))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid media asset type");
        }
        if (filename == null || filename.isBlank() || filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid asset filename");
        }
        return storageService.loadAsResource(assetKey + "/" + kind + "/" + filename);
    }

    private void enforceParentalIfRealMedia(MediaItem media, Long userId, String profileId) {
        if (media == null) return;
        String id = media.getId();
        if (id != null && (id.startsWith("live-") || sportsRepo.existsById(id))) {
            return;
        }
        if (!media.isAvailableToUsers()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Media title is not published");
        }
        parentalPolicy.enforceAllowedForPlayback(media, userId, profileId);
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
