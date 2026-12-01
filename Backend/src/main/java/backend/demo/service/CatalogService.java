package backend.demo.service;

import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.DtoMapper;
import backend.demo.dto.FeatureDtos.*;
import backend.demo.dto.SubscriptionDtos.PlanResponse;
import backend.demo.entity.*;
import backend.demo.exception.ApiException;
import backend.demo.repository.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class CatalogService {

    private final MediaItemRepository mediaRepo;
    private final UserFavoriteRepository favoriteRepo;
    private final ProfileWatchRecordRepository watchRepo;
    private final SubscriptionPlanRepository planRepo;
    private final GameItemRepository gameRepo;
    private final LiveChannelRepository channelRepo;
    private final SportsEventRepository sportsRepo;
    private final MediaRatingRepository ratingRepo;
    private final UserDownloadRepository downloadRepo;

    public CatalogService(
            MediaItemRepository mediaRepo,
            UserFavoriteRepository favoriteRepo,
            ProfileWatchRecordRepository watchRepo,
            SubscriptionPlanRepository planRepo,
            GameItemRepository gameRepo,
            LiveChannelRepository channelRepo,
            SportsEventRepository sportsRepo,
            MediaRatingRepository ratingRepo,
            UserDownloadRepository downloadRepo) {
        this.mediaRepo = mediaRepo;
        this.favoriteRepo = favoriteRepo;
        this.watchRepo = watchRepo;
        this.planRepo = planRepo;
        this.gameRepo = gameRepo;
        this.channelRepo = channelRepo;
        this.sportsRepo = sportsRepo;
        this.ratingRepo = ratingRepo;
        this.downloadRepo = downloadRepo;
    }

    public List<MediaResponse> getCatalog(
            String q, String type, String genre, String language, String nav,
            Long userId, String profileId) {

        List<MediaItem> all = mediaRepo.findByInCatalogTrueAndPublishedTrueOrderByCreatedAtDesc();
        Set<String> favorites = loadFavoriteIds(userId);
        Map<String, Integer> profileProgress = loadProfileProgress(userId, profileId);
        boolean isAuthenticated = userId != null;

        String query = q != null ? q.trim().toLowerCase() : "";

        return all.stream()
                .map(item -> DtoMapper.toMediaResponse(
                        item,
                        resolveProgress(item, profileProgress, isAuthenticated),
                        false))
                .filter(m -> {
                    boolean matchSearch = query.isEmpty() ||
                            (safeLower(m.title()) + " " + safeLower(m.genre()) + " " + safeLower(m.description()))
                                    .contains(query);
                    boolean matchType = isAll(type) || m.type().equalsIgnoreCase(type.trim());
                    boolean matchGenre = isAll(genre) || m.genre().equalsIgnoreCase(genre.trim());
                    boolean matchLanguage = isAll(language) || m.languages().stream()
                            .anyMatch(lang -> lang.equalsIgnoreCase(language.trim()));
                    boolean matchNav = matchNavFilter(nav, m, favorites);
                    return matchSearch && matchType && matchGenre && matchLanguage && matchNav;
                })
                .toList();
    }

    public List<MediaResponse> getFeaturedTitles() {
        return mediaRepo.findByFeaturedTrueAndPublishedTrueOrderByFeaturedOrderAsc().stream()
                .map(item -> DtoMapper.toMediaResponse(
                        item,
                        item.getProgress() != null ? item.getProgress() : 0,
                        true))
                .toList();
    }

    public MediaResponse getMediaById(String id, Long userId, String profileId) {
        MediaItem item = mediaRepo.findById(id)
                .filter(MediaItem::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media title not found"));
        Map<String, Integer> profileProgress = loadProfileProgress(userId, profileId);
        return DtoMapper.toMediaResponse(item, resolveProgress(item, profileProgress, userId != null), false);
    }

    public HomeResponse getHomeFeed(Long userId, String profileId, String genre) {
        List<MediaResponse> featuredTitles = getFeaturedTitles();
        List<MediaResponse> catalog = getCatalog(null, "All", "All", "All", "Home", userId, profileId);
        Map<String, Integer> userRatings = loadUserRatings(userId);

        List<MediaResponse> genreFiltered = isAll(genre)
                ? catalog
                : catalog.stream()
                        .filter(m -> matchesGenre(m, genre))
                        .toList();

        List<MediaResponse> continueWatching;
        if (userId != null) {
            continueWatching = watchRepo.findByUserIdAndProfileIdOrderByWatchCountDesc(userId, profileId).stream()
                    .filter(rec -> rec.getProgress() > 0)
                    .sorted(Comparator.comparing(ProfileWatchRecord::getLastWatchedAt).reversed())
                    .map(rec -> mediaRepo.findById(rec.getMediaId())
                            .filter(MediaItem::isPublished)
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
            if (entry.getValue() > 1 && !mostWatchedPool.containsKey(entry.getKey())) {
                mediaRepo.findById(entry.getKey())
                        .filter(MediaItem::isPublished)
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
                        .filter(MediaItem::isPublished)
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

    public List<GameResponse> getGames(String category, String q) {
        String query = q != null ? q.trim().toLowerCase() : "";
        boolean allCategories = category == null || category.isBlank()
                || "All".equalsIgnoreCase(category) || "All games".equalsIgnoreCase(category);

        return gameRepo.findAllByOrderBySortOrderAsc().stream()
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

    public List<LiveChannelResponse> getLiveChannels(String category) {
        boolean allCategories = isAll(category);
        return channelRepo.findAllByOrderByIdAsc().stream()
                .map(DtoMapper::toLiveChannelResponse)
                .filter(c -> allCategories || c.category().equalsIgnoreCase(category.trim()))
                .toList();
    }

    public LiveChannelWatchResponse watchLiveChannel(Long channelId) {
        LiveChannel channel = channelRepo.findById(channelId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Live channel not found"));
        return new LiveChannelWatchResponse(
                channel.getId(),
                channel.getName(),
                channel.getCategory(),
                channel.getViewers(),
                channel.getColor(),
                channel.isLive(),
                "Playing",
                "1080p HD"
        );
    }

    public GameLaunchResponse launchGame(String gameId) {
        GameItem game = gameRepo.findById(gameId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Game not found"));
        return new GameLaunchResponse(
                game.getId(),
                game.getTitle(),
                game.getCategory(),
                game.getPlayers(),
                "Launched",
                "gs-" + System.currentTimeMillis()
        );
    }

    public List<SportsEventResponse> getSportsEvents(String sport, String status) {
        boolean allSports = isAll(sport);
        boolean allStatus = isAll(status);
        return sportsRepo.findAllByOrderBySortOrderAsc().stream()
                .filter(e -> (allSports || e.getSport().equalsIgnoreCase(sport.trim()))
                        && (allStatus || e.getStatus().equalsIgnoreCase(status.trim())))
                .map(e -> new SportsEventResponse(
                        e.getId(), e.getTitle(), e.getSport(), e.getLeague(),
                        e.getTeams(), e.getStatus(), e.getScheduleTime(),
                        e.getViewers(), e.getVenue(), e.getColor()))
                .toList();
    }

    public List<MediaResponse> getKidsCatalog(String q, String genre) {
        String query = q != null ? q.trim().toLowerCase() : "";
        boolean allGenres = isAll(genre);
        return mediaRepo.findByKidsFriendlyTrueAndPublishedTrueOrderByCreatedAtDesc().stream()
                .map(DtoMapper::toMediaResponse)
                .filter(m -> {
                    boolean matchGenre = allGenres || m.genre().equalsIgnoreCase(genre.trim());
                    boolean matchSearch = query.isEmpty() ||
                            (safeLower(m.title()) + " " + safeLower(m.genre()) + " " + safeLower(m.description()))
                                    .contains(query);
                    return matchGenre && matchSearch;
                })
                .toList();
    }

    public MediaDetailsResponse getMediaDetails(String id, Long userId, String profileId) {
        MediaItem item = mediaRepo.findById(id)
                .filter(MediaItem::isPublished)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media title not found"));

        Map<String, Integer> profileProgress = loadProfileProgress(userId, profileId);
        MediaResponse mediaDto = DtoMapper.toMediaResponse(item, resolveProgress(item, profileProgress, userId != null), false);

        List<CastMemberResponse> cast = List.of(
                new CastMemberResponse("Lead Star", "Protagonist · " + item.getGenre(), "L"),
                new CastMemberResponse("Supporting Lead", "Co-Star", "S"),
                new CastMemberResponse("A. Director", "Director", "D"),
                new CastMemberResponse("M. Composer", "Original Score", "M")
        );

        List<TrailerResponse> trailers = List.of(
                new TrailerResponse(item.getId() + "-official", item.getTitle() + " — Official Trailer", "2:24", "Trailer", item.getImage()),
                new TrailerResponse(item.getId() + "-teaser", item.getTitle() + " — First Look Teaser", "1:12", "Teaser", item.getImage())
        );

        List<MediaResponse> similar = mediaRepo.findByInCatalogTrueAndPublishedTrueOrderByCreatedAtDesc().stream()
                .filter(m -> !m.getId().equals(item.getId()))
                .filter(m -> m.getGenre().equalsIgnoreCase(item.getGenre()) || m.getType().equalsIgnoreCase(item.getType()))
                .limit(6)
                .map(DtoMapper::toMediaResponse)
                .toList();

        int userRating = userId != null
                ? ratingRepo.findByUserIdAndMediaId(userId, id).map(MediaRating::getRating).orElse(0)
                : 0;
        boolean downloaded = userId != null && downloadRepo.existsByUserIdAndMediaId(userId, id);
        boolean isFavorite = userId != null && favoriteRepo.existsByUserIdAndMediaId(userId, id);

        return new MediaDetailsResponse(mediaDto, cast, trailers, similar, userRating, downloaded, isFavorite);
    }

    private boolean matchNavFilter(String nav, MediaResponse m, Set<String> favorites) {
        if (nav == null || nav.isBlank() || "Home".equalsIgnoreCase(nav)) return true;
        if ("Movies".equalsIgnoreCase(nav)) return "Movie".equalsIgnoreCase(m.type());
        if ("Series".equalsIgnoreCase(nav)) return "Series".equalsIgnoreCase(m.type());
        if ("My List".equalsIgnoreCase(nav)) return favorites.contains(m.id());
        if ("History".equalsIgnoreCase(nav)) return m.progress() != null && m.progress() > 0;
        return true;
    }

    private Set<String> loadFavoriteIds(Long userId) {
        if (userId == null) return Set.of();
        return favoriteRepo.findByUserIdOrderByCreatedAtAsc(userId).stream()
                .map(UserFavorite::getMediaId)
                .collect(Collectors.toSet());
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
            if (record.getWatchCount() > 0) {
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
                        .filter(MediaItem::isPublished)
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
