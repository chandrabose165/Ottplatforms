package backend.demo.service;

import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.DtoMapper;
import backend.demo.dto.FeatureDtos.*;
import backend.demo.dto.SubscriptionDtos.PlanResponse;
import backend.demo.entity.*;
import backend.demo.exception.ApiException;
import backend.demo.repository.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private static final List<String> SPORTS_CATEGORIES = List.of("Cricket", "Football", "Tennis", "Basketball", "Other");

    private final MediaItemRepository mediaRepo;
    private final SeasonRepository seasonRepo;
    private final EpisodeRepository episodeRepo;
    private final ProfileWatchRecordRepository watchRepo;
    private final SubscriptionPlanRepository planRepo;
    private final GameItemRepository gameRepo;
    private final GameHistoryRepository gameHistoryRepo;
    private final LiveChannelRepository channelRepo;
    private final LiveProgramRepository liveProgramRepo;
    private final SportsEventRepository sportsRepo;
    private final SportsTournamentRepository tournamentRepo;
    private final SportsTeamRepository teamRepo;
    private final MediaRatingRepository ratingRepo;
    private final UserDownloadRepository downloadRepo;
    private final VideoQualityRepository qualityRepo;
    private final AudioTrackRepository audioRepo;
    private final SubtitleTrackRepository subtitleRepo;
    private final UserSubscriptionRepository subscriptionRepo;
    private final ParentalPolicyService parentalPolicy;
    private final PaymentService paymentService;
    private final UserAccountRepository userRepo;
    private final MediaStorageService storageService;
    private final MediaProcessingService processingService;
    private final UserPlaybackPreferenceService preferenceService;

    public CatalogService(
            MediaItemRepository mediaRepo,
            SeasonRepository seasonRepo,
            EpisodeRepository episodeRepo,
            ProfileWatchRecordRepository watchRepo,
            SubscriptionPlanRepository planRepo,
            GameItemRepository gameRepo,
            GameHistoryRepository gameHistoryRepo,
            LiveChannelRepository channelRepo,
            LiveProgramRepository liveProgramRepo,
            SportsEventRepository sportsRepo,
            SportsTournamentRepository tournamentRepo,
            SportsTeamRepository teamRepo,
            MediaRatingRepository ratingRepo,
            UserDownloadRepository downloadRepo,
            VideoQualityRepository qualityRepo,
            AudioTrackRepository audioRepo,
            SubtitleTrackRepository subtitleRepo,
            UserSubscriptionRepository subscriptionRepo,
            ParentalPolicyService parentalPolicy,
            PaymentService paymentService,
            UserAccountRepository userRepo,
            MediaStorageService storageService,
            MediaProcessingService processingService,
            UserPlaybackPreferenceService preferenceService) {
        this.mediaRepo = mediaRepo;
        this.seasonRepo = seasonRepo;
        this.episodeRepo = episodeRepo;
        this.watchRepo = watchRepo;
        this.planRepo = planRepo;
        this.gameRepo = gameRepo;
        this.gameHistoryRepo = gameHistoryRepo;
        this.channelRepo = channelRepo;
        this.liveProgramRepo = liveProgramRepo;
        this.sportsRepo = sportsRepo;
        this.tournamentRepo = tournamentRepo;
        this.teamRepo = teamRepo;
        this.ratingRepo = ratingRepo;
        this.downloadRepo = downloadRepo;
        this.qualityRepo = qualityRepo;
        this.audioRepo = audioRepo;
        this.subtitleRepo = subtitleRepo;
        this.subscriptionRepo = subscriptionRepo;
        this.parentalPolicy = parentalPolicy;
        this.paymentService = paymentService;
        this.userRepo = userRepo;
        this.storageService = storageService;
        this.processingService = processingService;
        this.preferenceService = preferenceService;
    }

    public List<MediaResponse> getCatalog(
            String q, String type, String genre, String language, String nav,
            Long userId, String profileId) {
        return getCatalog(q, type, genre, language, null, nav, userId, profileId);
    }

    public List<MediaResponse> getCatalog(
            String q, String type, String genre, String language, Integer year, String nav,
            Long userId, String profileId) {

        List<MediaItem> all = mediaRepo.findByInCatalogTrueAndPublishedTrueOrderByCreatedAtDesc();
        Map<String, Integer> profileProgress = loadProfileProgress(userId, profileId);
        boolean isAuthenticated = userId != null;
        String query = q != null ? q.trim().toLowerCase() : "";

        return all.stream()
                .filter(MediaItem::isAvailableToUsers)
                .filter(item -> parentalPolicy.isAllowedForViewer(item, userId, profileId))
                .map(item -> DtoMapper.toMediaResponse(
                        item,
                        resolveProgress(item, profileProgress, isAuthenticated),
                        false))
                .filter(m -> {
                    boolean matchSearch = query.isEmpty() ||
                            (safeLower(m.title()) + " " + safeLower(m.genre()) + " " + safeLower(m.description()))
                                    .contains(query);
                    boolean matchType = isAll(type) || m.type().equalsIgnoreCase(type.trim());
                    boolean matchGenre = isAll(genre) || matchesGenre(m, genre);
                    boolean matchLanguage = isAll(language) || m.languages().stream()
                            .anyMatch(lang -> lang.equalsIgnoreCase(language.trim()))
                            || (m.originalLanguage() != null && m.originalLanguage().equalsIgnoreCase(language.trim()));
                    boolean matchYear = year == null || Objects.equals(m.year(), year);
                    boolean matchNav = matchNavFilter(nav, m);
                    return matchSearch && matchType && matchGenre && matchLanguage && matchYear && matchNav;
                })
                .toList();
    }

    public List<MediaResponse> getMovies(
            String q, String genre, String language, Integer year, Long userId, String profileId) {
        return getCatalog(q, "Movie", genre, language, year, "Movies", userId, profileId);
    }

    public List<MediaResponse> getSeriesList(
            String q, String genre, String language, Integer year, Long userId, String profileId) {
        return getCatalog(q, "Series", genre, language, year, "Series", userId, profileId);
    }

    public List<MediaResponse> getFeaturedTitles(Long userId, String profileId) {
        List<MediaResponse> banner = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();

        List<MediaItem> allAllowed = mediaRepo.findByInCatalogTrueAndPublishedTrueOrderByCreatedAtDesc().stream()
                .filter(MediaItem::isAvailableToUsers)
                .filter(item -> parentalPolicy.isAllowedForViewer(item, userId, profileId))
                .toList();

        // 1. Movies (latest 2)
        allAllowed.stream()
                .filter(m -> "Movie".equalsIgnoreCase(m.getType()) && !m.isKidsFriendly())
                .limit(2)
                .map(m -> withResolvedPreview(
                        m,
                        withRecentBadge(DtoMapper.toMediaResponse(m, m.getProgress() != null ? m.getProgress() : 0, true), "Movies · Recent")))
                .forEach(dto -> {
                    if (seenIds.add(dto.id())) banner.add(dto);
                });

        // 2. Series (latest 2)
        allAllowed.stream()
                .filter(m -> "Series".equalsIgnoreCase(m.getType()) && !m.isKidsFriendly())
                .limit(2)
                .map(m -> withResolvedPreview(
                        m,
                        withRecentBadge(DtoMapper.toMediaResponse(m, m.getProgress() != null ? m.getProgress() : 0, true), "Series · Recent")))
                .forEach(dto -> {
                    if (seenIds.add(dto.id())) banner.add(dto);
                });

        boolean kidsRestrictedContext = parentalPolicy.isKidsProfile(userId, profileId);
        if (!kidsRestrictedContext) {
            // 3. Live TV (latest 2 published channels)
            List<LiveChannel> liveList = new ArrayList<>(channelRepo.findAllByOrderByIdAsc().stream()
                    .filter(LiveChannel::isPublished)
                    .toList());
            Collections.reverse(liveList);
            liveList.stream()
                    .limit(2)
                    .map(this::toLiveChannelBannerItem)
                    .forEach(dto -> {
                        if (seenIds.add(dto.id())) banner.add(dto);
                    });

            // 4. Sports (latest 2 published matches)
            List<SportsEvent> sportsList = new ArrayList<>(sportsRepo.findAllByOrderBySortOrderAsc().stream()
                    .filter(SportsEvent::isPublished)
                    .toList());
            Collections.reverse(sportsList);
            sportsList.stream()
                    .limit(2)
                    .map(this::toSportsBannerItem)
                    .forEach(dto -> {
                        if (seenIds.add(dto.id())) banner.add(dto);
                    });

            // 5. Games (latest 2 published playable games)
            List<GameItem> gamesList = new ArrayList<>(gameRepo.findAllByOrderBySortOrderAsc().stream()
                    .filter(GameItem::isPublished)
                    .filter(g -> g.getLaunchUrl() != null && !g.getLaunchUrl().isBlank())
                    .toList());
            Collections.reverse(gamesList);
            gamesList.stream()
                    .limit(2)
                    .map(this::toGameBannerItem)
                    .forEach(dto -> {
                        if (seenIds.add(dto.id())) banner.add(dto);
                    });
        }

        // 6. Kids (latest 2 kids-friendly titles)
        allAllowed.stream()
                .filter(MediaItem::isKidsFriendly)
                .filter(m -> !seenIds.contains(m.getId()))
                .limit(2)
                .map(m -> withRecentBadge(DtoMapper.toMediaResponse(m, m.getProgress() != null ? m.getProgress() : 0, true), "Kids · Recent"))
                .forEach(dto -> {
                    if (seenIds.add(dto.id())) banner.add(dto);
                });

        return banner;
    }

    private MediaResponse withResolvedPreview(MediaItem item, MediaResponse dto) {
        // Banner video plays only when the admin added a trailer video file / trailer URL.
        return dto;
    }

    private MediaResponse withRecentBadge(MediaResponse dto, String moduleBadge) {
        String badge = (dto.badge() != null && !dto.badge().isBlank()) ? dto.badge() : moduleBadge;
        return new MediaResponse(
                dto.id(), dto.title(), dto.subtitle(), dto.description(), dto.genre(),
                dto.languages(), dto.year(), dto.rating(), dto.imdb(), dto.type(),
                dto.duration(), dto.progress(), dto.image(), badge, dto.tags(),
                dto.featured(), dto.published(), dto.seasons(), dto.episodes(),
                dto.seriesStatus(), dto.originalLanguage(), dto.originalResolution(),
                dto.processingStatus(), dto.processingProgress(), dto.hlsAvailable(),
                dto.country(), dto.ageRating(), dto.kidsFriendly(),
                dto.contentCategory(), dto.targetAgeGroup(),
                dto.backdropUrl(), dto.trailerUrl(), dto.thumbnailUrl(),
                dto.accessTier(), dto.purchasePrice(), dto.rentalPrice(), dto.rentalHours(), dto.publishAt(), dto.availableUntil()
        );
    }

    private MediaResponse toLiveChannelBannerItem(LiveChannel c) {
        List<LiveProgram> programs = liveProgramRepo.findByChannelIdOrderByIdAsc(c.getId());
        String subtitle = programs.stream()
                .filter(LiveProgram::isCurrentProgram)
                .findFirst()
                .map(p -> "On Now: " + p.getTitle() + " (" + p.getStartTime() + " - " + p.getEndTime() + ")")
                .orElse(c.getCategory() + " · " + (c.isLive() ? "Streaming Live" : "Channel"));
        List<String> langs = (c.getLanguage() != null && !c.getLanguage().isBlank())
                ? List.of(c.getLanguage())
                : List.of("English");
        return new MediaResponse(
                "live-" + c.getId(),
                c.getName(),
                subtitle,
                c.getCategory() + " live broadcast · " + (c.getViewers() != null ? c.getViewers() : "Live"),
                c.getCategory(),
                langs,
                java.time.Year.now().getValue(),
                "LIVE",
                null,
                "Live TV",
                c.isLive() ? "Live" : "Scheduled",
                0,
                c.getLogoUrl() != null ? c.getLogoUrl() : "",
                "Live TV · Recent",
                List.of(c.getCategory()),
                true,
                c.isPublished(),
                null,
                null,
                null,
                c.getLanguage(),
                "1080p",
                "READY",
                100,
                c.isLive(),
                null,
                "U",
                false,
                c.getCategory(),
                null,
                c.getLogoUrl(),
                null,
                c.getLogoUrl(),
                "FREE",
                null,
                null,
                48,
                null,
                null
        );
    }

    private MediaResponse toSportsBannerItem(SportsEvent ev) {
        boolean hlReady = ev.getHighlightPlaylistPath() != null && !ev.getHighlightPlaylistPath().isBlank()
                && "READY".equalsIgnoreCase(ev.getHighlightStatus());
        String subtitle = ev.getLeague() + " · " + ev.getTeams();
        String desc = (ev.getScoreSummary() != null && !ev.getScoreSummary().isBlank())
                ? ev.getScoreSummary() + " · " + ev.getVenue()
                : ev.getVenue() + " · " + ev.getScheduleTime();
        return new MediaResponse(
                ev.getId(),
                ev.getTitle(),
                subtitle,
                desc,
                ev.getSport(),
                List.of("English"),
                java.time.Year.now().getValue(),
                ev.getStatus(),
                null,
                "Sports",
                ev.getScheduleTime(),
                0,
                "",
                "Sports · Recent",
                List.of(ev.getSport(), ev.getStatus()),
                true,
                ev.isPublished(),
                null,
                null,
                null,
                "English",
                null,
                hlReady ? "READY" : "SCHEDULED",
                hlReady ? 100 : 0,
                hlReady,
                null,
                "U",
                false,
                ev.getSport(),
                null,
                null,
                null,
                null,
                "FREE",
                null,
                null,
                48,
                null,
                null
        );
    }

    private MediaResponse toGameBannerItem(GameItem g) {
        return new MediaResponse(
                g.getId(),
                g.getTitle(),
                g.getCategory() + " · " + g.getPlayers(),
                g.getDescription(),
                g.getCategory(),
                List.of("English"),
                java.time.Year.now().getValue(),
                "PLAY",
                null,
                "Games",
                g.getPlayers(),
                0,
                g.getImage(),
                "Games · Recent",
                List.of(g.getCategory()),
                true,
                g.isPublished(),
                null,
                null,
                null,
                "English",
                null,
                "READY",
                100,
                false,
                null,
                "U",
                false,
                g.getCategory(),
                null,
                g.getLaunchUrl(),
                null,
                g.getImage(),
                "FREE",
                null,
                null,
                48,
                null,
                null
        );
    }

    public MediaResponse getMediaById(String id, Long userId, String profileId) {
        MediaItem item = mediaRepo.findById(id)
                .filter(MediaItem::isAvailableToUsers)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media title not found"));
        parentalPolicy.enforceAllowedForPlayback(item, userId, profileId);
        Map<String, Integer> profileProgress = loadProfileProgress(userId, profileId);
        return DtoMapper.toMediaResponse(item, resolveProgress(item, profileProgress, userId != null), false);
    }

    public HomeResponse getHomeFeed(Long userId, String profileId, String genre) {
        List<MediaResponse> featuredTitles = getFeaturedTitles(userId, profileId);
        List<MediaResponse> catalog = getCatalog(null, "All", "All", "All", null, "Home", userId, profileId);
        Map<String, Integer> userRatings = loadUserRatings(userId);

        List<MediaResponse> genreFiltered = isAll(genre)
                ? catalog
                : catalog.stream()
                        .filter(m -> matchesGenre(m, genre))
                        .toList();

        List<MediaResponse> continueWatching;
        if (userId != null) {
            continueWatching = watchRepo.findByUserIdAndProfileIdOrderByWatchCountDesc(userId, profileId).stream()
                    .filter(rec -> rec.getProgress() > 0 && !rec.getMediaId().startsWith("ep-"))
                    .sorted(Comparator.comparing(ProfileWatchRecord::getLastWatchedAt).reversed())
                    .map(rec -> mediaRepo.findById(rec.getMediaId())
                            .filter(m -> parentalPolicy.isAllowedForViewer(m, userId, profileId))
                            .map(m -> DtoMapper.toMediaResponse(m, rec.getProgress(), false))
                            .orElse(null))
                    .filter(Objects::nonNull)
                    .toList();
        } else {
            continueWatching = catalog.stream()
                    .filter(m -> m.progress() != null && m.progress() > 0)
                    .toList();
        }

        Map<String, Integer> watchCounts = loadProfileWatchCounts(userId, profileId);
        Map<String, MediaResponse> mostWatchedPool = new LinkedHashMap<>();
        for (MediaResponse m : catalog) mostWatchedPool.put(m.id(), m);
        for (MediaResponse m : featuredTitles) mostWatchedPool.putIfAbsent(m.id(), m);
        for (Map.Entry<String, Integer> entry : watchCounts.entrySet()) {
            if (entry.getValue() > 1 && !mostWatchedPool.containsKey(entry.getKey()) && !entry.getKey().startsWith("ep-")) {
                mediaRepo.findById(entry.getKey())
                        .filter(m -> parentalPolicy.isAllowedForViewer(m, userId, profileId))
                        .map(DtoMapper::toMediaResponse)
                        .ifPresent(m -> mostWatchedPool.put(m.id(), m));
            }
        }
        List<MediaResponse> mostWatched = mostWatchedPool.values().stream()
                .filter(m -> watchCounts.getOrDefault(m.id(), 0) > 1)
                .sorted((a, b) -> Integer.compare(
                        watchCounts.getOrDefault(b.id(), 0),
                        watchCounts.getOrDefault(a.id(), 0)))
                .toList();

        List<MediaResponse> trending = computeTrending(genreFiltered, featuredTitles, genre);

        Map<String, MediaResponse> topPool = new LinkedHashMap<>();
        for (MediaResponse m : catalog) topPool.put(m.id(), m);
        for (MediaResponse m : featuredTitles) topPool.putIfAbsent(m.id(), m);
        for (String ratedId : userRatings.keySet()) {
            if (!topPool.containsKey(ratedId)) {
                mediaRepo.findById(ratedId)
                        .filter(m -> parentalPolicy.isAllowedForViewer(m, userId, profileId))
                        .map(DtoMapper::toMediaResponse)
                        .ifPresent(m -> topPool.put(m.id(), m));
            }
        }

        List<MediaResponse> topRated = topPool.values().stream()
                .sorted(Comparator
                        .comparingDouble((MediaResponse m) -> effectiveTopScore(m, userRatings))
                        .thenComparingDouble(m -> parseRating(m.rating()))
                        .reversed())
                .limit(5)
                .toList();

        List<MediaResponse> topTenMovies = catalog.stream()
                .filter(m -> "Movie".equalsIgnoreCase(m.type()))
                .sorted(Comparator.comparingDouble((MediaResponse m) -> parseRating(m.rating())).reversed())
                .limit(10)
                .toList();

        List<PlanResponse> plans = planRepo.findAllByOrderBySortOrderAsc().stream()
                .map(DtoMapper::toPlanResponse)
                .toList();

        return new HomeResponse(
                featuredTitles,
                catalog,
                continueWatching,
                mostWatched,
                trending,
                topRated,
                topTenMovies,
                plans
        );
    }

    public SeriesDetailsResponse getSeriesDetails(String seriesId, Long userId, String profileId) {
        MediaItem series = mediaRepo.findById(seriesId)
                .filter(m -> m.isAvailableToUsers() && "Series".equalsIgnoreCase(m.getType()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Series not found"));
        parentalPolicy.enforceAllowedForPlayback(series, userId, profileId);

        Map<String, ProfileWatchRecord> epWatchRecords = new HashMap<>();
        if (userId != null && profileId != null && !profileId.isBlank()) {
            for (ProfileWatchRecord rec : watchRepo.findByUserIdAndProfileIdOrderByWatchCountDesc(userId, profileId)) {
                if (rec.getMediaId().startsWith("ep-")) {
                    epWatchRecords.put(rec.getMediaId(), rec);
                }
            }
        }

        List<Season> seasons = seasonRepo.findBySeriesIdOrderBySeasonNumberAsc(seriesId).stream()
                .filter(Season::isPublished)
                .toList();
        List<SeasonResponse> seasonResponses = new ArrayList<>();
        EpisodeResponse continueEp = null;
        Instant latestWatch = null;

        for (Season s : seasons) {
            List<Episode> eps = episodeRepo.findBySeasonIdOrderByEpisodeNumberAsc(s.getId()).stream()
                    .filter(Episode::isPublished)
                    .toList();
            List<EpisodeResponse> epResponses = new ArrayList<>();
            for (Episode ep : eps) {
                EpisodeResponse epDto = toEpisodeResponse(ep, epWatchRecords.get(ep.mediaAssetKey()));
                epResponses.add(epDto);
                ProfileWatchRecord wr = epWatchRecords.get(ep.mediaAssetKey());
                if (wr != null && wr.getProgress() > 0 && wr.getProgress() < 95) {
                    if (latestWatch == null || wr.getLastWatchedAt().isAfter(latestWatch)) {
                        latestWatch = wr.getLastWatchedAt();
                        continueEp = epDto;
                    }
                }
            }
            seasonResponses.add(new SeasonResponse(
                    s.getId(), s.getSeriesId(), s.getSeasonNumber(), s.getTitle(),
                    s.getDescription(), s.getReleaseYear(), s.isPublished(), epResponses));
        }

        if (continueEp == null && !seasonResponses.isEmpty() && !seasonResponses.get(0).episodes().isEmpty()) {
            continueEp = seasonResponses.get(0).episodes().get(0);
        }

        List<MediaResponse> similar = mediaRepo.findByInCatalogTrueAndPublishedTrueOrderByCreatedAtDesc().stream()
                .filter(MediaItem::isAvailableToUsers)
                .filter(m -> !m.getId().equals(series.getId()) && "Series".equalsIgnoreCase(m.getType()))
                .filter(m -> parentalPolicy.isAllowedForViewer(m, userId, profileId))
                .limit(6)
                .map(DtoMapper::toMediaResponse)
                .toList();

        return new SeriesDetailsResponse(
                DtoMapper.toMediaResponse(series),
                seasonResponses,
                continueEp,
                similar
        );
    }

    public List<SeasonResponse> getPublishedSeasons(String seriesId, Long userId, String profileId) {
        return getSeriesDetails(seriesId, userId, profileId).seasons();
    }

    public List<EpisodeResponse> getPublishedEpisodesForSeason(Long seasonId, Long userId, String profileId) {
        Season season = seasonRepo.findById(seasonId)
                .filter(Season::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Season not found"));
        MediaItem series = mediaRepo.findById(season.getSeriesId())
                .filter(MediaItem::isAvailableToUsers)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Series not found"));
        parentalPolicy.enforceAllowedForPlayback(series, userId, profileId);
        return episodeRepo.findBySeasonIdOrderByEpisodeNumberAsc(seasonId).stream()
                .filter(Episode::isPublished)
                .map(ep -> toEpisodeResponse(ep, null))
                .toList();
    }

    public EpisodePlaybackStreamResponse getEpisodePlaybackStream(Long userId, Long episodeId, String profileIdParam) {
        Episode ep = episodeRepo.findById(episodeId)
                .filter(Episode::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
        Season season = seasonRepo.findById(ep.getSeasonId())
                .filter(Season::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Season not found"));
        MediaItem series = mediaRepo.findById(ep.getSeriesId())
                .filter(MediaItem::isAvailableToUsers)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Series not found"));

        String profileId = (profileIdParam != null && !profileIdParam.isBlank()) ? profileIdParam.trim() : "Person";
        parentalPolicy.enforceAllowedForPlayback(series, userId, profileId);

        String assetKey = ep.mediaAssetKey();
        ProfileWatchRecord record = userId != null
                ? watchRepo.findByUserIdAndProfileIdAndMediaId(userId, profileId, assetKey).orElse(null)
                : null;
        boolean isAdmin = userId != null && userRepo.findById(userId)
                .map(u -> "ADMIN".equalsIgnoreCase(u.getRole()))
                .orElse(false);
        boolean hasSub = userId != null && paymentService.hasActiveSubscription(userId);
        boolean accessGranted = paymentService.hasMediaAccess(userId, series, isAdmin);
        boolean requiresPayment = !accessGranted;

        Episode nextEp = findNextEpisode(series.getId(), season, ep);
        Integer nextSeasonNum = null;
        if (nextEp != null) {
            nextSeasonNum = nextEp.getSeasonId().equals(season.getId())
                    ? season.getSeasonNumber()
                    : seasonRepo.findById(nextEp.getSeasonId()).map(Season::getSeasonNumber).orElse(null);
        }

        List<PlayerQualityOption> qualities = loadQualityOptions(assetKey);
        boolean hlsAvailable = ep.getMasterPlaylistPath() != null && !ep.getMasterPlaylistPath().isBlank()
                && !"FAILED".equalsIgnoreCase(ep.getProcessingStatus())
                && !"NO_VIDEO".equalsIgnoreCase(ep.getProcessingStatus())
                && !qualities.isEmpty();
        List<PlayerAudioOption> audioTracks = loadAudioOptions(assetKey);
        List<PlayerSubtitleOption> subtitleTracks = loadSubtitleOptions(assetKey, "/api/episodes/" + ep.getId() + "/subtitles.vtt");

        List<String> availableQualities = qualities.isEmpty()
                ? List.of()
                : java.util.stream.Stream.concat(
                        java.util.stream.Stream.of("Auto"),
                        qualities.stream().map(PlayerQualityOption::qualityLabel))
                        .toList();

        List<String> availableAudioLanguages = !audioTracks.isEmpty()
                ? audioTracks.stream().map(PlayerAudioOption::trackName).toList()
                : List.of();

        LinkedHashSet<String> subsSet = new LinkedHashSet<>();
        subsSet.add("Off");
        subtitleTracks.forEach(s -> subsSet.add(s.displayName()));
        List<String> availableSubtitles = List.copyOf(subsSet);

        UserPlaybackPreference accountPref = preferenceService.findEntity(userId);
        String selectedQuality = (record != null && record.getQuality() != null
                && availableQualities.contains(record.getQuality()))
                ? record.getQuality()
                : "Auto";
        String defaultAudio = audioTracks.stream()
                .filter(PlayerAudioOption::defaultTrack)
                .map(PlayerAudioOption::trackName)
                .findFirst()
                .orElse(availableAudioLanguages.isEmpty()
                        ? (ep.getOriginalLanguage() != null ? ep.getOriginalLanguage() : "English")
                        : availableAudioLanguages.get(0));
        String selectedAudio = defaultAudio;
        if (record != null && record.getAudioLanguage() != null) {
            selectedAudio = audioTracks.stream()
                    .filter(a -> a.trackName().equalsIgnoreCase(record.getAudioLanguage())
                            || a.languageName().equalsIgnoreCase(record.getAudioLanguage())
                            || a.languageCode().equalsIgnoreCase(record.getAudioLanguage()))
                    .map(PlayerAudioOption::trackName)
                    .findFirst()
                    .orElse(audioTracks.isEmpty() ? record.getAudioLanguage() : defaultAudio);
        } else if (accountPref != null && accountPref.getPreferredAudioLanguage() != null && !audioTracks.isEmpty()) {
            selectedAudio = audioTracks.stream()
                    .filter(a -> a.languageCode().equalsIgnoreCase(accountPref.getPreferredAudioLanguage()))
                    .map(PlayerAudioOption::trackName)
                    .findFirst()
                    .orElse(defaultAudio);
        }
        String defaultSub = subtitleTracks.stream()
                .filter(PlayerSubtitleOption::defaultTrack)
                .map(PlayerSubtitleOption::displayName)
                .findFirst()
                .orElse("Off");
        String selectedSubtitles = defaultSub;
        if (record != null && record.getSubtitles() != null && availableSubtitles.contains(record.getSubtitles())) {
            selectedSubtitles = record.getSubtitles();
        } else if (accountPref != null && accountPref.getPreferredSubtitleLanguage() != null) {
            if ("off".equalsIgnoreCase(accountPref.getPreferredSubtitleLanguage())) {
                selectedSubtitles = "Off";
            } else {
                selectedSubtitles = subtitleTracks.stream()
                        .filter(s -> s.languageCode().equalsIgnoreCase(accountPref.getPreferredSubtitleLanguage()))
                        .map(PlayerSubtitleOption::displayName)
                        .findFirst()
                        .orElse(defaultSub);
            }
        }

        return new EpisodePlaybackStreamResponse(
                ep.getId(),
                season.getId(),
                season.getSeasonNumber(),
                ep.getEpisodeNumber(),
                series.getId(),
                series.getTitle(),
                ep.getTitle(),
                profileId,
                record != null ? record.getProgress() : 0,
                record != null ? record.getElapsedSeconds() : 0,
                hasSub || accessGranted,
                hlsAvailable && accessGranted,
                (hlsAvailable && accessGranted) ? "/api/episodes/" + ep.getId() + "/hls/master.m3u8" : null,
                ep.getProcessingStatus() != null ? ep.getProcessingStatus() : "READY",
                nextEp != null ? nextEp.getId() : null,
                nextSeasonNum,
                nextEp != null ? nextEp.getEpisodeNumber() : null,
                nextEp != null ? nextEp.getTitle() : null,
                selectedQuality,
                availableQualities,
                qualities,
                selectedAudio,
                availableAudioLanguages,
                audioTracks,
                selectedSubtitles,
                availableSubtitles,
                subtitleTracks,
                accessGranted,
                requiresPayment,
                series.getAccessTier() != null ? series.getAccessTier() : "FREE",
                series.getPurchasePrice(),
                series.getRentalPrice(),
                series.getRentalHours(),
                ep.getDurationSeconds(),
                nextEp != null
                        ? (nextEp.getThumbnailUrl() != null && !nextEp.getThumbnailUrl().isBlank()
                                ? nextEp.getThumbnailUrl()
                                : series.getImage())
                        : null,
                nextEp != null ? nextEp.getDuration() : null,
                ep.getIntroStartSeconds(),
                ep.getIntroEndSeconds(),
                ep.getRecapStartSeconds(),
                ep.getRecapEndSeconds(),
                ep.getCreditsStartSeconds()
        );
    }

    public List<GameResponse> getGames(String category, String q) {
        String query = q != null ? q.trim().toLowerCase() : "";
        boolean allCategories = category == null || category.isBlank()
                || "All".equalsIgnoreCase(category) || "All games".equalsIgnoreCase(category);

        return gameRepo.findAllByOrderBySortOrderAsc().stream()
                .filter(GameItem::isPublished)
                .filter(g -> g.getLaunchUrl() != null && !g.getLaunchUrl().isBlank())
                .map(DtoMapper::toGameResponse)
                .filter(g -> {
                    boolean matchesCategory = allCategories || g.category().equalsIgnoreCase(category.trim());
                    boolean matchesSearch = query.isEmpty() ||
                            (safeLower(g.title()) + " " + safeLower(g.category()) + " " + safeLower(g.description()))
                                    .contains(query);
                    return matchesCategory && matchesSearch;
                })
                .toList();
    }

    public GameResponse getGameById(String id) {
        GameItem game = gameRepo.findById(id)
                .filter(GameItem::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Game not found"));
        return DtoMapper.toGameResponse(game);
    }

    public List<String> getGameCategories() {
        return gameRepo.findAllByOrderBySortOrderAsc().stream()
                .filter(GameItem::isPublished)
                .filter(g -> g.getLaunchUrl() != null && !g.getLaunchUrl().isBlank())
                .map(GameItem::getCategory)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    @Transactional
    public GameLaunchResponse launchGame(Long userId, String profileIdParam, String gameId) {
        GameItem game = gameRepo.findById(gameId)
                .filter(GameItem::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Game not found"));
        if (!game.isAvailable() || game.getLaunchUrl() == null || game.getLaunchUrl().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Game '" + game.getTitle() + "' is currently unavailable for play");
        }
        if (userId != null) {
            String profileId = (profileIdParam != null && !profileIdParam.isBlank()) ? profileIdParam.trim() : "Person";
            GameHistory hist = gameHistoryRepo.findByUserIdAndProfileIdAndGameId(userId, profileId, gameId)
                    .orElseGet(() -> {
                        GameHistory h = new GameHistory();
                        h.setUserId(userId);
                        h.setProfileId(profileId);
                        h.setGameId(gameId);
                        return h;
                    });
            hist.setPlayCount(hist.getPlayCount() + 1);
            hist.setLastPlayedAt(Instant.now());
            gameHistoryRepo.save(hist);
        }
        return new GameLaunchResponse(
                game.getId(),
                game.getTitle(),
                game.getCategory(),
                game.getPlayers(),
                "Launched",
                "gs-" + System.currentTimeMillis(),
                game.getLaunchUrl(),
                game.isAvailable(),
                game.getAvailabilityStatus() != null ? game.getAvailabilityStatus() : "AVAILABLE"
        );
    }

    public List<GameHistoryResponse> getGameHistory(Long userId, String profileIdParam) {
        String profileId = (profileIdParam != null && !profileIdParam.isBlank()) ? profileIdParam.trim() : "Person";
        return gameHistoryRepo.findByUserIdAndProfileIdOrderByLastPlayedAtDesc(userId, profileId).stream()
                .map(h -> gameRepo.findById(h.getGameId())
                        .filter(GameItem::isPublished)
                        .map(g -> new GameHistoryResponse(
                                g.getId(), g.getTitle(), g.getCategory(), g.getImage(),
                                g.getLaunchUrl(), g.isAvailable(), h.getPlayCount(), h.getLastPlayedAt()))
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
    }

    public List<LiveChannelResponse> getLiveChannels(String category, String language, String q) {
        boolean allCategories = isAll(category);
        boolean allLanguages = isAll(language);
        String query = q != null ? q.trim().toLowerCase() : "";
        return channelRepo.findAllByOrderByIdAsc().stream()
                .filter(LiveChannel::isPublished)
                .filter(c -> allCategories || c.getCategory().equalsIgnoreCase(category.trim()))
                .filter(c -> allLanguages || (c.getLanguage() != null && c.getLanguage().equalsIgnoreCase(language.trim())))
                .filter(c -> query.isEmpty() || (safeLower(c.getName()) + " " + safeLower(c.getCategory()) + " " + safeLower(c.getLanguage())).contains(query))
                .map(c -> DtoMapper.toLiveChannelResponse(c, liveProgramRepo.findByChannelIdOrderByIdAsc(c.getId())))
                .toList();
    }

    public LiveChannelResponse getLiveChannelById(Long channelId) {
        LiveChannel channel = channelRepo.findById(channelId)
                .filter(LiveChannel::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Live channel not found"));
        return DtoMapper.toLiveChannelResponse(channel, liveProgramRepo.findByChannelIdOrderByIdAsc(channelId));
    }

    public List<LiveProgramResponse> getLivePrograms(Long channelId) {
        if (channelId != null) {
            return liveProgramRepo.findByChannelIdOrderByIdAsc(channelId).stream()
                    .map(DtoMapper::toLiveProgramResponse)
                    .toList();
        }
        return liveProgramRepo.findAllByOrderByChannelIdAscIdAsc().stream()
                .map(DtoMapper::toLiveProgramResponse)
                .toList();
    }

    public LiveChannelWatchResponse watchLiveChannel(Long userId, Long channelId) {
        if (userId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Sign in required to access live TV stream");
        }
        LiveChannel channel = channelRepo.findById(channelId)
                .filter(LiveChannel::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Live channel not found"));
        LiveChannelResponse dto = DtoMapper.toLiveChannelResponse(
                channel, liveProgramRepo.findByChannelIdOrderByIdAsc(channelId));

        boolean streamReady = channel.isLive() && channel.getStreamUrl() != null && !channel.getStreamUrl().isBlank();
        return new LiveChannelWatchResponse(
                channel.getId(),
                channel.getName(),
                channel.getCategory(),
                channel.getViewers(),
                channel.getColor(),
                channel.isLive(),
                streamReady ? "Playing" : "Stream currently offline or unconfigured",
                channel.isLive() ? "1080p HD" : "Offline",
                channel.getLanguage(),
                channel.getLogoUrl(),
                channel.getStreamFormat() != null ? channel.getStreamFormat() : "HLS",
                streamReady ? channel.getStreamUrl() : null,
                dto.currentProgram(),
                dto.upcomingPrograms()
        );
    }

    public List<String> getSportsCategories() {
        return SPORTS_CATEGORIES;
    }

    public List<SportsTeamResponse> getSportsTeams(String sport) {
        List<SportsTeam> list = isAll(sport)
                ? teamRepo.findAllByOrderByNameAsc()
                : teamRepo.findBySportIgnoreCaseOrderByNameAsc(sport.trim());
        return list.stream().map(DtoMapper::toSportsTeamResponse).toList();
    }

    public List<SportsTournamentResponse> getSportsTournaments(String sport) {
        List<SportsTournament> list = isAll(sport)
                ? tournamentRepo.findAllByOrderByNameAsc()
                : tournamentRepo.findBySportIgnoreCaseOrderByNameAsc(sport.trim());
        return list.stream().map(DtoMapper::toSportsTournamentResponse).toList();
    }

    public List<SportsEventResponse> getSportsEvents(String sport, String status, String tournamentId) {
        boolean allSports = isAll(sport);
        boolean allStatus = isAll(status);
        boolean allTournaments = isAll(tournamentId);
        return sportsRepo.findAllByOrderBySortOrderAsc().stream()
                .filter(SportsEvent::isPublished)
                .filter(e -> (allSports || e.getSport().equalsIgnoreCase(sport.trim()))
                        && (allStatus || e.getStatus().equalsIgnoreCase(status.trim()))
                        && (allTournaments || tournamentId.trim().equals(e.getTournamentId())))
                .map(DtoMapper::toSportsEventResponse)
                .toList();
    }

    public SportsEventResponse getSportsEventById(String id) {
        SportsEvent ev = sportsRepo.findById(id)
                .filter(SportsEvent::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Sports match not found"));
        return DtoMapper.toSportsEventResponse(ev);
    }

    public SportsHighlightStreamResponse getSportsStream(Long userId, String eventId) {
        if (userId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Sign in required to stream live sports or highlights");
        }
        SportsEvent ev = sportsRepo.findById(eventId)
                .filter(SportsEvent::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Sports match not found"));
        boolean hlReady = ev.getHighlightPlaylistPath() != null && !ev.getHighlightPlaylistPath().isBlank()
                && "READY".equalsIgnoreCase(ev.getHighlightStatus());
        boolean hasLive = ev.getStreamUrl() != null && !ev.getStreamUrl().isBlank()
                && "Live".equalsIgnoreCase(ev.getStatus());
        return new SportsHighlightStreamResponse(
                ev.getId(),
                ev.getTitle(),
                ev.getSport(),
                ev.getStatus(),
                hasLive,
                hasLive ? ev.getStreamUrl() : null,
                hlReady,
                ev.getHighlightStatus(),
                hlReady ? "/api/sports/matches/" + ev.getId() + "/hls/master.m3u8" : null,
                loadQualityOptions("sport-" + ev.getId())
        );
    }

    public List<MediaResponse> getKidsCatalog(
            String q, String genre, String category, String ageGroup, Long userId, String profileId) {
        String query = q != null ? q.trim().toLowerCase() : "";
        boolean allGenres = isAll(genre);
        boolean allCategories = isAll(category);
        boolean allAges = isAll(ageGroup);

        return mediaRepo.findByKidsFriendlyTrueAndPublishedTrueOrderByCreatedAtDesc().stream()
                .filter(MediaItem::isAvailableToUsers)
                .filter(item -> parentalPolicy.isAllowedForViewer(item, userId, profileId))
                .map(DtoMapper::toMediaResponse)
                .filter(m -> {
                    boolean matchGenre = allGenres || matchesGenre(m, genre);
                    boolean matchCat = allCategories
                            || (m.contentCategory() != null && m.contentCategory().equalsIgnoreCase(category.trim()))
                            || m.type().equalsIgnoreCase(category.trim());
                    boolean matchAge = allAges
                            || (m.targetAgeGroup() != null && m.targetAgeGroup().equalsIgnoreCase(ageGroup.trim()))
                            || (m.ageRating() != null && m.ageRating().equalsIgnoreCase(ageGroup.trim()));
                    boolean matchSearch = query.isEmpty() ||
                            (safeLower(m.title()) + " " + safeLower(m.genre()) + " " + safeLower(m.description()))
                                    .contains(query);
                    return matchGenre && matchCat && matchAge && matchSearch;
                })
                .toList();
    }

    public MediaDetailsResponse getMediaDetails(String id, Long userId, String profileId) {
        MediaItem item = mediaRepo.findById(id)
                .filter(MediaItem::isAvailableToUsers)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media title not found"));
        parentalPolicy.enforceAllowedForPlayback(item, userId, profileId);

        Map<String, Integer> profileProgress = loadProfileProgress(userId, profileId);
        MediaResponse mediaDto = DtoMapper.toMediaResponse(item, resolveProgress(item, profileProgress, userId != null), false);

        List<CastMemberResponse> cast = List.of();
        List<TrailerResponse> trailers = (item.getTrailerUrl() != null && !item.getTrailerUrl().isBlank())
                ? List.of(new TrailerResponse(
                        item.getId() + "-official",
                        item.getTitle() + " — Official Trailer",
                        "Trailer",
                        "Trailer",
                        item.getImage(),
                        item.getTrailerUrl()))
                : List.of();

        List<MediaResponse> similar = mediaRepo.findByInCatalogTrueAndPublishedTrueOrderByCreatedAtDesc().stream()
                .filter(MediaItem::isAvailableToUsers)
                .filter(m -> !m.getId().equals(item.getId()))
                .filter(m -> parentalPolicy.isAllowedForViewer(m, userId, profileId))
                .filter(m -> m.getGenre().equalsIgnoreCase(item.getGenre()) || m.getType().equalsIgnoreCase(item.getType()))
                .limit(6)
                .map(DtoMapper::toMediaResponse)
                .toList();

        int userRating = userId != null
                ? ratingRepo.findByUserIdAndMediaId(userId, id).map(MediaRating::getRating).orElse(0)
                : 0;
        boolean downloaded = userId != null && downloadRepo.existsByUserIdAndMediaId(userId, id);

        return new MediaDetailsResponse(mediaDto, cast, trailers, similar, userRating, downloaded, false);
    }

    private EpisodeResponse toEpisodeResponse(Episode ep, ProfileWatchRecord wr) {
        String key = ep.mediaAssetKey();
        List<PlayerQualityOption> readyQualities = loadQualityOptions(key);
        boolean hlsReady = ep.getMasterPlaylistPath() != null && !ep.getMasterPlaylistPath().isBlank()
                && !"FAILED".equalsIgnoreCase(ep.getProcessingStatus())
                && !"NO_VIDEO".equalsIgnoreCase(ep.getProcessingStatus())
                && !readyQualities.isEmpty();
        return new EpisodeResponse(
                ep.getId(),
                ep.getSeasonId(),
                ep.getSeriesId(),
                ep.getEpisodeNumber(),
                ep.getTitle(),
                ep.getDescription(),
                ep.getDuration(),
                ep.getDurationSeconds(),
                ep.getThumbnailUrl(),
                ep.getOriginalLanguage(),
                ep.getOriginalResolution(),
                ep.getProcessingStatus() != null ? ep.getProcessingStatus() : "READY",
                ep.getProcessingProgress() != null ? ep.getProcessingProgress() : 100,
                ep.getProcessingError(),
                hlsReady,
                hlsReady ? "/api/episodes/" + ep.getId() + "/hls/master.m3u8" : null,
                ep.isPublished(),
                wr != null ? wr.getProgress() : 0,
                wr != null ? wr.getElapsedSeconds() : 0,
                readyQualities,
                loadAudioOptions(key),
                loadSubtitleOptions(key, "/api/episodes/" + ep.getId() + "/subtitles.vtt"),
                ep.getIntroStartSeconds(),
                ep.getIntroEndSeconds(),
                ep.getRecapStartSeconds(),
                ep.getRecapEndSeconds(),
                ep.getCreditsStartSeconds()
        );
    }

    private Episode findNextEpisode(String seriesId, Season currentSeason, Episode currentEpisode) {
        List<Episode> sameSeason = episodeRepo.findBySeasonIdOrderByEpisodeNumberAsc(currentSeason.getId()).stream()
                .filter(Episode::isPublished)
                .toList();
        for (Episode candidate : sameSeason) {
            if (candidate.getEpisodeNumber() > currentEpisode.getEpisodeNumber()) {
                return candidate;
            }
        }
        List<Season> allSeasons = seasonRepo.findBySeriesIdOrderBySeasonNumberAsc(seriesId).stream()
                .filter(Season::isPublished)
                .filter(s -> s.getSeasonNumber() > currentSeason.getSeasonNumber())
                .toList();
        for (Season nextSeason : allSeasons) {
            List<Episode> eps = episodeRepo.findBySeasonIdOrderByEpisodeNumberAsc(nextSeason.getId()).stream()
                    .filter(Episode::isPublished)
                    .toList();
            if (!eps.isEmpty()) {
                return eps.get(0);
            }
        }
        return null;
    }

    private List<PlayerQualityOption> loadQualityOptions(String assetKey) {
        return qualityRepo.findByMediaIdOrderByHeightAsc(assetKey).stream()
                .filter(q -> "READY".equals(q.getStatus()))
                .map(q -> new PlayerQualityOption(
                        q.getId(), q.getQualityLabel(), q.getDisplayLabel(),
                        q.getWidth(), q.getHeight(), q.getBitrateKbps(), q.getCodec(), q.getStatus()))
                .toList();
    }

    private List<PlayerAudioOption> loadAudioOptions(String assetKey) {
        String hlsPrefix = assetKey.startsWith("ep-")
                ? "/api/episodes/" + assetKey.substring(3) + "/hls/"
                : "/api/playback/" + assetKey + "/hls/";
        return audioRepo.findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(assetKey).stream()
                .filter(AudioTrack::isReadyForPlayback)
                .map(a -> new PlayerAudioOption(
                        a.getId(), a.getLanguageCode(), a.getLanguageName(), a.getTrackName(),
                        a.getCodec(), a.getChannels(), a.isOriginalTrack(), a.isDefaultTrack(), a.getStatus(),
                        true, hlsPrefix + "a_" + a.getId() + "/index.m3u8"))
                .toList();
    }

    private List<PlayerSubtitleOption> loadSubtitleOptions(String assetKey, String vttBasePath) {
        return subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey).stream()
                .map(s -> new PlayerSubtitleOption(
                        s.getId(), s.getLanguageCode(), s.getLanguageName(), s.getDisplayName(),
                        s.getSubtitleFormat(), s.isDefaultTrack(),
                        vttBasePath + "?lang=" + s.getLanguageCode()))
                .toList();
    }

    private boolean matchNavFilter(String nav, MediaResponse m) {
        if (nav == null || nav.isBlank() || "Home".equalsIgnoreCase(nav)) return true;
        if ("Movies".equalsIgnoreCase(nav)) return "Movie".equalsIgnoreCase(m.type());
        if ("Series".equalsIgnoreCase(nav)) return "Series".equalsIgnoreCase(m.type());
        if ("History".equalsIgnoreCase(nav)) return m.progress() != null && m.progress() > 0;
        return true;
    }

    private Map<String, Integer> loadProfileProgress(Long userId, String profileId) {
        if (userId == null || profileId == null || profileId.isBlank()) return Map.of();
        return watchRepo.findByUserIdAndProfileIdOrderByWatchCountDesc(userId, profileId).stream()
                .collect(Collectors.toMap(
                        ProfileWatchRecord::getMediaId,
                        ProfileWatchRecord::getProgress,
                        (a, b) -> b));
    }

    private Map<String, Integer> loadProfileWatchCounts(Long userId, String profileId) {
        if (userId == null || profileId == null || profileId.isBlank()) return Map.of();
        return watchRepo.findByUserIdAndProfileIdOrderByWatchCountDesc(userId, profileId).stream()
                .collect(Collectors.toMap(
                        ProfileWatchRecord::getMediaId,
                        ProfileWatchRecord::getWatchCount,
                        Integer::sum));
    }

    private int resolveProgress(MediaItem item, Map<String, Integer> profileProgress, boolean isAuthenticated) {
        if (profileProgress.containsKey(item.getId())) {
            return profileProgress.get(item.getId());
        }
        if (isAuthenticated) {
            return 0;
        }
        return item.getProgress() != null ? item.getProgress() : 0;
    }

    private boolean isAll(String value) {
        return value == null || value.isBlank() || "All".equalsIgnoreCase(value.trim());
    }

    private boolean matchesGenre(MediaResponse media, String genre) {
        if (isAll(genre)) return true;
        String target = genre.trim();
        if (media.genre() != null && media.genre().equalsIgnoreCase(target)) return true;
        return media.tags() != null && media.tags().stream().anyMatch(tag -> tag.equalsIgnoreCase(target));
    }

    private String safeLower(String val) {
        return val == null ? "" : val.toLowerCase();
    }

    private double parseRating(String rating) {
        try {
            return Double.parseDouble(rating);
        } catch (Exception ex) {
            return 0.0;
        }
    }

    private Map<String, Integer> loadUserRatings(Long userId) {
        if (userId == null) return Map.of();
        return ratingRepo.findByUserId(userId).stream()
                .collect(Collectors.toMap(
                        MediaRating::getMediaId,
                        MediaRating::getRating,
                        (a, b) -> b));
    }

    private double effectiveTopScore(MediaResponse media, Map<String, Integer> userRatings) {
        Integer stars = userRatings.get(media.id());
        if (stars != null && stars > 0) {
            return switch (stars) {
                case 5 -> 10.0;
                case 4 -> 9.5;
                case 3 -> 7.5;
                case 2 -> 4.0;
                default -> 2.0;
            };
        }
        return parseRating(media.rating());
    }

    private List<MediaResponse> computeTrending(
            List<MediaResponse> genreFilteredCatalog,
            List<MediaResponse> featuredTitles,
            String genre) {
        Map<String, Integer> globalWatchTotals = new HashMap<>();
        Map<String, Set<Long>> distinctWatchers = new HashMap<>();
        for (ProfileWatchRecord record : watchRepo.findAll()) {
            if (record.getWatchCount() > 0 && !record.getMediaId().startsWith("ep-")) {
                globalWatchTotals.merge(record.getMediaId(), record.getWatchCount(), Integer::sum);
                distinctWatchers.computeIfAbsent(record.getMediaId(), k -> new HashSet<>())
                        .add(record.getUserId());
            }
        }

        Map<String, int[]> ratingStats = new HashMap<>();
        for (MediaRating rating : ratingRepo.findAll()) {
            int[] stats = ratingStats.computeIfAbsent(rating.getMediaId(), k -> new int[2]);
            stats[0] += rating.getRating();
            stats[1] += 1;
        }

        Map<String, MediaResponse> pool = new LinkedHashMap<>();
        for (MediaResponse m : genreFilteredCatalog) {
            pool.put(m.id(), m);
        }
        for (MediaResponse m : featuredTitles) {
            if (isAll(genre) || matchesGenre(m, genre)) {
                pool.putIfAbsent(m.id(), m);
            }
        }
        Set<String> activeIds = new HashSet<>(globalWatchTotals.keySet());
        activeIds.addAll(ratingStats.keySet());
        for (String id : activeIds) {
            if (!pool.containsKey(id)) {
                mediaRepo.findById(id)
                        .filter(MediaItem::isAvailableToUsers)
                        .map(DtoMapper::toMediaResponse)
                        .filter(m -> isAll(genre) || matchesGenre(m, genre))
                        .ifPresent(m -> pool.put(m.id(), m));
            }
        }

        return pool.values().stream()
                .sorted(Comparator
                        .comparingInt((MediaResponse m) -> trendingTier(m, globalWatchTotals, ratingStats))
                        .thenComparingDouble(m -> trendingScore(m, globalWatchTotals, distinctWatchers, ratingStats))
                        .reversed())
                .limit(8)
                .toList();
    }

    private int trendingTier(
            MediaResponse media,
            Map<String, Integer> globalWatchTotals,
            Map<String, int[]> ratingStats) {
        boolean goodRating = hasGoodTrendingRating(media, ratingStats.get(media.id()));
        int watches = globalWatchTotals.getOrDefault(media.id(), 0);
        if (goodRating && watches > 0) return 2;
        if (goodRating) return 1;
        return 0;
    }

    private double trendingScore(
            MediaResponse media,
            Map<String, Integer> globalWatchTotals,
            Map<String, Set<Long>> distinctWatchers,
            Map<String, int[]> ratingStats) {
        int watchers = distinctWatchers.getOrDefault(media.id(), Set.of()).size();
        int totalWatches = globalWatchTotals.getOrDefault(media.id(), 0);
        double ratingScore = effectiveTrendingRating(media, ratingStats.get(media.id()));
        return watchers * 1000.0 + totalWatches * 100.0 + ratingScore;
    }

    private boolean hasGoodTrendingRating(MediaResponse media, int[] stats) {
        double baseRating = parseRating(media.rating());
        if (stats != null && stats[1] > 0) {
            double avgStars = (double) stats[0] / stats[1];
            return avgStars >= 3.5 || (avgStars >= 3.0 && baseRating >= 8.0);
        }
        return baseRating >= 8.0;
    }

    private double effectiveTrendingRating(MediaResponse media, int[] stats) {
        double baseRating = parseRating(media.rating());
        if (stats != null && stats[1] > 0) {
            double avgStars = (double) stats[0] / stats[1];
            return (baseRating + (avgStars * 2.0) * stats[1]) / (1.0 + stats[1]);
        }
        return baseRating;
    }
}
