package backend.demo.service;

import backend.demo.dto.AdminDtos.*;
import backend.demo.dto.AuthDtos.UserResponse;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.DtoMapper;
import backend.demo.dto.FeatureDtos.SportsEventResponse;
import backend.demo.entity.*;
import backend.demo.exception.ApiException;
import backend.demo.repository.*;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AdminService {

    private final MediaItemRepository mediaRepo;
    private final SeasonRepository seasonRepo;
    private final EpisodeRepository episodeRepo;
    private final LiveChannelRepository channelRepo;
    private final LiveProgramRepository liveProgramRepo;
    private final SportsEventRepository sportsRepo;
    private final SportsTournamentRepository tournamentRepo;
    private final SportsTeamRepository teamRepo;
    private final GameItemRepository gameRepo;
    private final GameHistoryRepository gameHistoryRepo;
    private final UserAccountRepository userRepo;
    private final UserSubscriptionRepository subscriptionRepo;
    private final PaymentTransactionRepository paymentRepo;
    private final PlatformSettingsRepository settingsRepo;
    private final ActivityLogRepository activityRepo;
    private final UserFavoriteRepository favoriteRepo;
    private final ProfileWatchRecordRepository watchRepo;
    private final MediaRatingRepository ratingRepo;
    private final UserDownloadRepository downloadRepo;
    private final UserProfileRepository profileRepo;
    private final UserNotificationRepository notificationRepo;
    private final ParentalControlRepository parentalRepo;
    private final UserPlaybackPreferenceRepository playbackPrefRepo;
    private final VideoQualityRepository qualityRepo;
    private final AudioTrackRepository audioRepo;
    private final SubtitleTrackRepository subtitleRepo;
    private final MediaStorageService storageService;
    private final MediaProcessingService processingService;
    private final ExternalSportsSyncService externalSportsSyncService;
    private final PaymentService paymentService;

    public AdminService(
            MediaItemRepository mediaRepo,
            SeasonRepository seasonRepo,
            EpisodeRepository episodeRepo,
            LiveChannelRepository channelRepo,
            LiveProgramRepository liveProgramRepo,
            SportsEventRepository sportsRepo,
            SportsTournamentRepository tournamentRepo,
            SportsTeamRepository teamRepo,
            GameItemRepository gameRepo,
            GameHistoryRepository gameHistoryRepo,
            UserAccountRepository userRepo,
            UserSubscriptionRepository subscriptionRepo,
            PaymentTransactionRepository paymentRepo,
            PlatformSettingsRepository settingsRepo,
            ActivityLogRepository activityRepo,
            UserFavoriteRepository favoriteRepo,
            ProfileWatchRecordRepository watchRepo,
            MediaRatingRepository ratingRepo,
            UserDownloadRepository downloadRepo,
            UserProfileRepository profileRepo,
            UserNotificationRepository notificationRepo,
            ParentalControlRepository parentalRepo,
            UserPlaybackPreferenceRepository playbackPrefRepo,
            VideoQualityRepository qualityRepo,
            AudioTrackRepository audioRepo,
            SubtitleTrackRepository subtitleRepo,
            MediaStorageService storageService,
            MediaProcessingService processingService,
            ExternalSportsSyncService externalSportsSyncService,
            PaymentService paymentService) {
        this.mediaRepo = mediaRepo;
        this.seasonRepo = seasonRepo;
        this.episodeRepo = episodeRepo;
        this.channelRepo = channelRepo;
        this.liveProgramRepo = liveProgramRepo;
        this.sportsRepo = sportsRepo;
        this.tournamentRepo = tournamentRepo;
        this.teamRepo = teamRepo;
        this.gameRepo = gameRepo;
        this.gameHistoryRepo = gameHistoryRepo;
        this.userRepo = userRepo;
        this.subscriptionRepo = subscriptionRepo;
        this.paymentRepo = paymentRepo;
        this.settingsRepo = settingsRepo;
        this.activityRepo = activityRepo;
        this.favoriteRepo = favoriteRepo;
        this.watchRepo = watchRepo;
        this.ratingRepo = ratingRepo;
        this.downloadRepo = downloadRepo;
        this.profileRepo = profileRepo;
        this.notificationRepo = notificationRepo;
        this.parentalRepo = parentalRepo;
        this.playbackPrefRepo = playbackPrefRepo;
        this.qualityRepo = qualityRepo;
        this.audioRepo = audioRepo;
        this.subtitleRepo = subtitleRepo;
        this.storageService = storageService;
        this.processingService = processingService;
        this.externalSportsSyncService = externalSportsSyncService;
        this.paymentService = paymentService;
    }

    public DashboardResponse getDashboard() {
        long userCount = userRepo.count();
        long streamCount = watchRepo.findAll().stream().mapToLong(ProfileWatchRecord::getWatchCount).sum();
        int paidRevenue = paymentRepo.findByStatusInOrderByCreatedAtDesc(List.of("CAPTURED", "Paid")).stream()
                .mapToInt(PaymentTransaction::getAmountValue)
                .sum();
        long titlesCount = mediaRepo.count();

        List<DashboardStat> stats = List.of(
                new DashboardStat("Total Users", String.valueOf(userCount), titlesCount + " titles"),
                new DashboardStat("Total Streams", String.valueOf(Math.max(streamCount, 0)), "Live DB"),
                new DashboardStat("Revenue", "₹" + paidRevenue, "Verified")
        );

        List<ActivityItem> activity = activityRepo.findTop10ByOrderByCreatedAtDesc().stream()
                .map(DtoMapper::toActivityItem)
                .toList();

        return new DashboardResponse(stats, activity);
    }

    public List<MediaResponse> getContent(String q) {
        String query = q != null ? q.trim().toLowerCase() : "";
        return mediaRepo.findAllByOrderByCreatedAtDesc().stream()
                .filter(MediaItem::isInCatalog)
                .filter(item -> {
                    if (query.isEmpty()) return true;
                    String typeAlias = "Series".equalsIgnoreCase(item.getType()) ? "Web Series" : "";
                    String searchable = (item.getTitle() + " " + item.getType() + " " + typeAlias + " " + item.getGenre())
                            .toLowerCase();
                    return searchable.contains(query);
                })
                .map(DtoMapper::toMediaResponse)
                .toList();
    }

    @Transactional
    public MediaResponse createContent(CreateContentRequest request) {
        String title = request.title().trim();
        String rawType = (request.type() != null && !request.type().isBlank()) ? request.type().trim() : "Movie";
        String type = "Web Series".equalsIgnoreCase(rawType) ? "Series" : rawType;
        String genre = (request.genre() != null && !request.genre().isBlank()) ? request.genre().trim() : "Action";
        int year = request.year() != null ? request.year() : java.time.Year.now().getValue();
        String rating = (request.rating() != null && !request.rating().isBlank()) ? request.rating().trim() : "7.0";

        String duration;
        if (request.duration() != null && !request.duration().isBlank()) {
            duration = request.duration().trim();
        } else if ("Series".equalsIgnoreCase(type)) {
            int epMins = request.episodeDurationMinutes() != null ? request.episodeDurationMinutes() : 45;
            duration = epMins + " min";
        } else {
            int mins = request.durationMinutes() != null ? request.durationMinutes() : 120;
            duration = mins + " min";
        }

        List<String> languages = (request.languages() != null && !request.languages().isEmpty())
                ? request.languages().stream().map(String::trim).filter(s -> !s.isEmpty()).toList()
                : List.of("English");

        MediaItem item = new MediaItem();
        item.setId("admin-" + System.currentTimeMillis());
        item.setTitle(title);
        item.setType(type);
        item.setGenre(genre);
        item.setDescription(request.description() != null ? request.description().trim() : "");
        item.setYear(year);
        item.setRating(rating);
        item.setDuration(duration);
        item.setOriginalLanguage(request.originalLanguage() != null && !request.originalLanguage().isBlank()
                ? request.originalLanguage().trim()
                : languages.get(0));
        item.setLanguages(languages);
        item.setImage(request.image() != null ? request.image().trim() : "");
        item.setBackdropUrl(trimOrNull(request.backdropUrl()));
        item.setTrailerUrl(trimOrNull(request.trailerUrl()));
        item.setThumbnailUrl(trimOrNull(request.thumbnailUrl()));
        item.setAccessTier(normalizeAccessTier(request.accessTier()));
        item.setPurchasePrice(request.purchasePrice() != null && request.purchasePrice() > 0 ? request.purchasePrice() : null);
        item.setRentalPrice(request.rentalPrice() != null && request.rentalPrice() > 0 ? request.rentalPrice() : null);
        item.setRentalHours(request.rentalHours() != null && request.rentalHours() > 0 ? request.rentalHours() : 48);
        item.setCountry(trimOrNull(request.country()));
        item.setAgeRating(request.ageRating() != null && !request.ageRating().isBlank()
                ? request.ageRating().trim()
                : (Boolean.TRUE.equals(request.kidsFriendly()) ? "U" : "UA 13+"));
        item.setKidsFriendly(Boolean.TRUE.equals(request.kidsFriendly())
                || "Cartoons".equalsIgnoreCase(request.contentCategory())
                || "Educational".equalsIgnoreCase(request.contentCategory()));
        item.setContentCategory(trimOrNull(request.contentCategory()));
        item.setTargetAgeGroup(trimOrNull(request.targetAgeGroup()));
        item.setProgress(0);
        item.setInCatalog(true);
        item.setFeatured(Boolean.TRUE.equals(request.featured()));
        item.setPublished(Boolean.TRUE.equals(request.published()));
        item.setImdb(trimOrNull(request.imdb()));
        item.setSubtitle(trimOrNull(request.subtitle()));
        item.setBadge(trimOrNull(request.badge()));
        if (request.tags() != null && !request.tags().isEmpty()) {
            item.setTags(new ArrayList<>(request.tags().stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .toList()));
        }
        Instant parsedPublishAt = parseOptionalInstant(request.publishAt());
        Instant parsedAvailableUntil = parseOptionalInstant(request.availableUntil());
        validatePublishWindow(parsedPublishAt, parsedAvailableUntil);
        item.setPublishAt(parsedPublishAt);
        item.setAvailableUntil(parsedAvailableUntil);
        item.setIntroStartSeconds(sanitizeTimestamp(request.introStartSeconds()));
        item.setIntroEndSeconds(sanitizeTimestamp(request.introEndSeconds()));
        item.setRecapStartSeconds(sanitizeTimestamp(request.recapStartSeconds()));
        item.setRecapEndSeconds(sanitizeTimestamp(request.recapEndSeconds()));
        item.setCreditsStartSeconds(sanitizeTimestamp(request.creditsStartSeconds()));
        item.setProcessingStatus("NO_VIDEO");
        item.setProcessingProgress(0);
        item.setUpdatedAt(Instant.now());

        if ("Series".equalsIgnoreCase(item.getType())) {
            item.setSeasons(request.seasons() != null ? request.seasons() : 1);
            item.setEpisodes(request.episodes() != null ? request.episodes() : 0);
            item.setSeriesStatus(request.seriesStatus() != null && !request.seriesStatus().isBlank()
                    ? request.seriesStatus().trim()
                    : "Ongoing");
        }

        item = mediaRepo.save(item);

        if ("Series".equalsIgnoreCase(item.getType())) {
            int initialSeasons = item.getSeasons() != null ? Math.max(1, item.getSeasons()) : 1;
            for (int sNum = 1; sNum <= initialSeasons; sNum++) {
                Season season = new Season();
                season.setSeriesId(item.getId());
                season.setSeasonNumber(sNum);
                season.setTitle("Season " + sNum);
                season.setReleaseYear(year);
                season.setPublished(item.isPublished());
                seasonRepo.save(season);
            }
        }

        recordActivity("movie", "Movie".equalsIgnoreCase(item.getType()) ? "New Movie Added" : "New Series Added",
                item.getTitle(), "text-blue-400");

        return DtoMapper.toMediaResponse(item);
    }

    @Transactional
    public MediaResponse togglePublish(String id) {
        MediaItem item = mediaRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Content item not found"));
        item.setPublished(!item.isPublished());
        if (item.isPublished()) {
            item.setPublishAt(null);
            if (item.getAvailableUntil() != null && !item.getAvailableUntil().isAfter(Instant.now())) {
                item.setAvailableUntil(null);
            }
        }
        item = mediaRepo.save(item);
        return DtoMapper.toMediaResponse(item);
    }

    @Transactional
    public MediaAssetsResponse uploadContentWithVideo(
            String title,
            String type,
            String genre,
            String description,
            Integer year,
            String originalLanguage,
            List<String> languages,
            String rating,
            Integer durationMinutes,
            Integer seasons,
            Integer episodes,
            Integer episodeDurationMinutes,
            String seriesStatus,
            String imageUrl,
            MultipartFile posterFile,
            MultipartFile videoFile,
            Boolean published,
            String country,
            String ageRating,
            Boolean kidsFriendly,
            String contentCategory,
            String targetAgeGroup,
            MultipartFile backdropFile,
            MultipartFile trailerFile) {
        return uploadContentWithVideo(
                title, type, genre, description, year, originalLanguage, languages, rating,
                durationMinutes, null, seasons, episodes, episodeDurationMinutes, seriesStatus,
                imageUrl, posterFile, videoFile, published, country, ageRating,
                kidsFriendly, contentCategory, targetAgeGroup, backdropFile, trailerFile,
                null, null, null, null, null,
                null, null, null, null, null);
    }

    @Transactional
    public MediaAssetsResponse uploadContentWithVideo(
            String title,
            String type,
            String genre,
            String description,
            Integer year,
            String originalLanguage,
            List<String> languages,
            String rating,
            Integer durationMinutes,
            String duration,
            Integer seasons,
            Integer episodes,
            Integer episodeDurationMinutes,
            String seriesStatus,
            String imageUrl,
            MultipartFile posterFile,
            MultipartFile videoFile,
            Boolean published,
            String country,
            String ageRating,
            Boolean kidsFriendly,
            String contentCategory,
            String targetAgeGroup,
            MultipartFile backdropFile,
            MultipartFile trailerFile,
            String accessTier,
            String backdropUrl,
            String trailerUrl,
            String publishAt,
            String availableUntil,
            String thumbnailUrl,
            MultipartFile thumbnailFile,
            List<String> tags,
            Boolean featured,
            String imdb) {
        if (title == null || title.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Title is required");
        }
        String resolvedOrigLang = (originalLanguage != null && !originalLanguage.isBlank())
                ? originalLanguage.trim()
                : "Telugu";
        List<String> langList = (languages != null && !languages.isEmpty())
                ? languages.stream().map(String::trim).filter(s -> !s.isEmpty()).toList()
                : List.of(resolvedOrigLang);

        CreateContentRequest baseReq = new CreateContentRequest(
                title.trim(), type, genre, description, year, resolvedOrigLang, langList, rating,
                durationMinutes, duration, seasons, episodes, episodeDurationMinutes, seriesStatus,
                imageUrl, published != null ? published : Boolean.TRUE,
                country, ageRating, kidsFriendly, contentCategory, targetAgeGroup,
                backdropUrl, trailerUrl, thumbnailUrl,
                accessTier, null, null, null, publishAt, availableUntil,
                null, null, null, null, null,
                tags, featured, imdb, null, null
        );
        MediaResponse created = createContent(baseReq);
        MediaItem item = requireMediaItem(created.id());

        if (posterFile != null && !posterFile.isEmpty()) {
            String posterRel = storageService.storePoster(item.getId(), posterFile);
            String filename = Paths.get(posterRel).getFileName().toString();
            item.setImage("/api/media-assets/" + item.getId() + "/poster/" + filename);
        }
        if (backdropFile != null && !backdropFile.isEmpty()) {
            String rel = storageService.storeBackdrop(item.getId(), backdropFile);
            String filename = Paths.get(rel).getFileName().toString();
            item.setBackdropUrl("/api/media-assets/" + item.getId() + "/backdrop/" + filename);
        }
        if (thumbnailFile != null && !thumbnailFile.isEmpty()) {
            String rel = storageService.storeThumbnail(item.getId(), thumbnailFile);
            String filename = Paths.get(rel).getFileName().toString();
            item.setThumbnailUrl("/api/media-assets/" + item.getId() + "/thumbnail/" + filename);
        }
        if (trailerFile != null && !trailerFile.isEmpty()) {
            String rel = storageService.storeTrailer(item.getId(), trailerFile);
            String filename = Paths.get(rel).getFileName().toString();
            item.setTrailerUrl("/api/media-assets/" + item.getId() + "/trailer/" + filename);
        }

        if (videoFile != null && !videoFile.isEmpty()) {
            String relVideo = storageService.storeVideoSource(item.getId(), videoFile);
            item.setSourceFilePath(relVideo);
            item.setOriginalFilename(videoFile.getOriginalFilename());
            item.setSourceFileSize(videoFile.getSize());
            item.setProcessingStatus("UPLOADED");
            item.setProcessingProgress(10);
            item.setProcessingError(null);
            item.setUpdatedAt(Instant.now());
            mediaRepo.save(item);
            triggerAsyncProcessingAfterCommit(item.getId());
        } else {
            item.setUpdatedAt(Instant.now());
            mediaRepo.save(item);
        }
        return getMediaAssets(item.getId());
    }

    @Transactional
    public MediaAssetsResponse uploadVideoForExistingContent(String id, MultipartFile videoFile) {
        MediaItem item = requireMediaItem(id);
        if (item.getSourceFilePath() != null) {
            storageService.deleteRelativePath(item.getSourceFilePath());
        }
        String relVideo = storageService.storeVideoSource(id, videoFile);
        item.setSourceFilePath(relVideo);
        item.setOriginalFilename(videoFile.getOriginalFilename());
        item.setSourceFileSize(videoFile.getSize());
        item.setProcessingStatus("UPLOADED");
        item.setProcessingProgress(10);
        item.setProcessingError(null);
        item.setUpdatedAt(Instant.now());
        mediaRepo.save(item);
        triggerAsyncProcessingAfterCommit(id);
        return getMediaAssets(id);
    }

    @Transactional
    public MediaAssetsResponse uploadPosterForExistingContent(String id, MultipartFile posterFile) {
        MediaItem item = requireMediaItem(id);
        String posterRel = storageService.storePoster(id, posterFile);
        String filename = Paths.get(posterRel).getFileName().toString();
        item.setImage("/api/media-assets/" + id + "/poster/" + filename);
        item.setUpdatedAt(Instant.now());
        mediaRepo.save(item);
        return getMediaAssets(id);
    }

    @Transactional
    public MediaAssetsResponse uploadBackdropForContent(String id, MultipartFile backdropFile) {
        MediaItem item = requireMediaItem(id);
        String rel = storageService.storeBackdrop(id, backdropFile);
        String filename = Paths.get(rel).getFileName().toString();
        item.setBackdropUrl("/api/media-assets/" + id + "/backdrop/" + filename);
        item.setUpdatedAt(Instant.now());
        mediaRepo.save(item);
        return getMediaAssets(id);
    }

    @Transactional
    public MediaAssetsResponse uploadTrailerForContent(String id, MultipartFile trailerFile) {
        MediaItem item = requireMediaItem(id);
        String rel = storageService.storeTrailer(id, trailerFile);
        String filename = Paths.get(rel).getFileName().toString();
        item.setTrailerUrl("/api/media-assets/" + id + "/trailer/" + filename);
        item.setUpdatedAt(Instant.now());
        mediaRepo.save(item);
        return getMediaAssets(id);
    }

    @Transactional
    public MediaAssetsResponse uploadThumbnailForContent(String id, MultipartFile thumbnailFile) {
        MediaItem item = requireMediaItem(id);
        String rel = storageService.storeThumbnail(id, thumbnailFile);
        String filename = Paths.get(rel).getFileName().toString();
        item.setThumbnailUrl("/api/media-assets/" + id + "/thumbnail/" + filename);
        item.setUpdatedAt(Instant.now());
        mediaRepo.save(item);
        return getMediaAssets(id);
    }

    @Transactional
    public MediaAssetsResponse updateContentMetadata(String id, UpdateContentRequest request) {
        MediaItem item = requireMediaItem(id);
        if (request.title() != null && !request.title().isBlank()) item.setTitle(request.title().trim());
        if (request.type() != null && !request.type().isBlank()) item.setType(request.type().trim());
        if (request.genre() != null && !request.genre().isBlank()) item.setGenre(request.genre().trim());
        if (request.description() != null) item.setDescription(request.description().trim());
        if (request.year() != null) item.setYear(request.year());
        if (request.originalLanguage() != null && !request.originalLanguage().isBlank()) {
            item.setOriginalLanguage(request.originalLanguage().trim());
        }
        if (request.languages() != null && !request.languages().isEmpty()) {
            item.setLanguages(new ArrayList<>(request.languages().stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .toList()));
        }
        if (request.tags() != null) {
            item.setTags(new ArrayList<>(request.tags().stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .toList()));
        }
        if (request.featured() != null) item.setFeatured(request.featured());
        if (request.rating() != null && !request.rating().isBlank()) item.setRating(request.rating().trim());
        if (request.duration() != null && !request.duration().isBlank()) item.setDuration(request.duration().trim());
        if (request.seasons() != null) item.setSeasons(request.seasons());
        if (request.episodes() != null) item.setEpisodes(request.episodes());
        if (request.seriesStatus() != null) item.setSeriesStatus(request.seriesStatus());
        if (request.published() != null) item.setPublished(request.published());
        if (request.publishAt() != null) item.setPublishAt(parseOptionalInstant(request.publishAt()));
        if (request.availableUntil() != null) item.setAvailableUntil(parseOptionalInstant(request.availableUntil()));
        validatePublishWindow(item.getPublishAt(), item.getAvailableUntil());
        if (request.country() != null) item.setCountry(trimOrNull(request.country()));
        if (request.ageRating() != null && !request.ageRating().isBlank()) item.setAgeRating(request.ageRating().trim());
        if (request.kidsFriendly() != null) item.setKidsFriendly(request.kidsFriendly());
        if (request.contentCategory() != null) item.setContentCategory(trimOrNull(request.contentCategory()));
        if (request.targetAgeGroup() != null) item.setTargetAgeGroup(trimOrNull(request.targetAgeGroup()));
        if (request.image() != null) item.setImage(request.image().trim());
        if (request.backdropUrl() != null) item.setBackdropUrl(trimOrNull(request.backdropUrl()));
        if (request.trailerUrl() != null) item.setTrailerUrl(trimOrNull(request.trailerUrl()));
        if (request.thumbnailUrl() != null) item.setThumbnailUrl(trimOrNull(request.thumbnailUrl()));
        if (request.accessTier() != null) item.setAccessTier(normalizeAccessTier(request.accessTier()));
        if (request.purchasePrice() != null) item.setPurchasePrice(request.purchasePrice() > 0 ? request.purchasePrice() : null);
        if (request.rentalPrice() != null) item.setRentalPrice(request.rentalPrice() > 0 ? request.rentalPrice() : null);
        if (request.rentalHours() != null && request.rentalHours() > 0) item.setRentalHours(request.rentalHours());
        if (request.introStartSeconds() != null) item.setIntroStartSeconds(sanitizeTimestamp(request.introStartSeconds()));
        if (request.introEndSeconds() != null) item.setIntroEndSeconds(sanitizeTimestamp(request.introEndSeconds()));
        if (request.recapStartSeconds() != null) item.setRecapStartSeconds(sanitizeTimestamp(request.recapStartSeconds()));
        if (request.recapEndSeconds() != null) item.setRecapEndSeconds(sanitizeTimestamp(request.recapEndSeconds()));
        if (request.creditsStartSeconds() != null) item.setCreditsStartSeconds(sanitizeTimestamp(request.creditsStartSeconds()));
        if (request.imdb() != null) item.setImdb(trimOrNull(request.imdb()));
        if (request.subtitle() != null) item.setSubtitle(trimOrNull(request.subtitle()));
        if (request.badge() != null) item.setBadge(trimOrNull(request.badge()));
        item.setUpdatedAt(Instant.now());
        mediaRepo.save(item);
        return getMediaAssets(id);
    }

    @Transactional
    public MediaAssetsResponse retryProcessing(String id) {
        MediaItem item = requireMediaItem(id);
        if (item.getSourceFilePath() == null || item.getSourceFilePath().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No source video file is uploaded for this movie");
        }
        item.setProcessingStatus("UPLOADED");
        item.setProcessingProgress(10);
        item.setProcessingError(null);
        item.setUpdatedAt(Instant.now());
        mediaRepo.save(item);
        triggerAsyncProcessingAfterCommit(id);
        return getMediaAssets(id);
    }

    public MediaAssetsResponse getMediaAssets(String id) {
        MediaItem item = requireMediaItem(id);
        return buildMediaAssetsResponse(item.getId(), DtoMapper.toMediaResponse(item), item);
    }

    @Transactional
    public void deleteContent(String id) {
        if (!mediaRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Content item not found");
        }
        for (Episode ep : episodeRepo.findBySeriesIdOrderBySeasonIdAscEpisodeNumberAsc(id)) {
            processingService.deleteAllMediaAssets(ep.mediaAssetKey());
            episodeRepo.delete(ep);
        }
        seasonRepo.deleteBySeriesId(id);
        favoriteRepo.deleteByMediaId(id);
        watchRepo.deleteByMediaId(id);
        ratingRepo.deleteByMediaId(id);
        downloadRepo.deleteByMediaId(id);
        processingService.deleteAllMediaAssets(id);
        mediaRepo.deleteById(id);
    }

    // --- SERIES -> SEASONS -> EPISODES MANAGEMENT ---

    public List<SeasonResponse> getAdminSeasons(String seriesId) {
        requireMediaItem(seriesId);
        return seasonRepo.findBySeriesIdOrderBySeasonNumberAsc(seriesId).stream()
                .map(s -> new SeasonResponse(
                        s.getId(), s.getSeriesId(), s.getSeasonNumber(), s.getTitle(),
                        s.getDescription(), s.getReleaseYear(), s.isPublished(),
                        episodeRepo.findBySeasonIdOrderByEpisodeNumberAsc(s.getId()).stream()
                                .map(this::toAdminEpisodeResponse)
                                .toList()))
                .toList();
    }

    @Transactional
    public SeasonResponse createSeason(String seriesId, SeasonRequest request) {
        MediaItem series = requireMediaItem(seriesId);
        int seasonNumber = request.seasonNumber() != null
                ? request.seasonNumber()
                : (seasonRepo.findBySeriesIdOrderBySeasonNumberAsc(seriesId).size() + 1);
        Season season = new Season();
        season.setSeriesId(seriesId);
        season.setSeasonNumber(seasonNumber);
        season.setTitle(request.title().trim());
        season.setDescription(trimOrNull(request.description()));
        season.setReleaseYear(request.releaseYear() != null ? request.releaseYear() : series.getYear());
        season.setPublished(request.published() != null ? request.published() : Boolean.TRUE);
        season = seasonRepo.save(season);

        series.setSeasons((int) seasonRepo.findBySeriesIdOrderBySeasonNumberAsc(seriesId).size());
        mediaRepo.save(series);

        return new SeasonResponse(season.getId(), season.getSeriesId(), season.getSeasonNumber(),
                season.getTitle(), season.getDescription(), season.getReleaseYear(), season.isPublished(), List.of());
    }

    @Transactional
    public SeasonResponse updateSeason(Long seasonId, SeasonRequest request) {
        Season season = seasonRepo.findById(seasonId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Season not found"));
        if (request.seasonNumber() != null) season.setSeasonNumber(request.seasonNumber());
        if (request.title() != null && !request.title().isBlank()) season.setTitle(request.title().trim());
        if (request.description() != null) season.setDescription(trimOrNull(request.description()));
        if (request.releaseYear() != null) season.setReleaseYear(request.releaseYear());
        if (request.published() != null) season.setPublished(request.published());
        season = seasonRepo.save(season);
        return new SeasonResponse(season.getId(), season.getSeriesId(), season.getSeasonNumber(),
                season.getTitle(), season.getDescription(), season.getReleaseYear(), season.isPublished(),
                episodeRepo.findBySeasonIdOrderByEpisodeNumberAsc(season.getId()).stream()
                        .map(this::toAdminEpisodeResponse).toList());
    }

    @Transactional
    public void deleteSeason(Long seasonId) {
        Season season = seasonRepo.findById(seasonId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Season not found"));
        for (Episode ep : episodeRepo.findBySeasonIdOrderByEpisodeNumberAsc(seasonId)) {
            processingService.deleteAllMediaAssets(ep.mediaAssetKey());
            episodeRepo.delete(ep);
        }
        seasonRepo.delete(season);
        syncSeriesCounts(season.getSeriesId());
    }

    public List<EpisodeResponse> getSeasonEpisodes(Long seasonId) {
        if (!seasonRepo.existsById(seasonId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Season not found");
        }
        return episodeRepo.findBySeasonIdOrderByEpisodeNumberAsc(seasonId).stream()
                .map(this::toAdminEpisodeResponse)
                .toList();
    }

    @Transactional
    public EpisodeResponse createEpisode(
            Long seasonId,
            Integer episodeNumber,
            String title,
            String description,
            String duration,
            String originalLanguage,
            Boolean published,
            MultipartFile thumbnailFile,
            MultipartFile videoFile) {
        Season season = seasonRepo.findById(seasonId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Season not found"));
        if (title == null || title.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Episode title is required");
        }
        int nextNum = episodeNumber != null
                ? episodeNumber
                : (episodeRepo.findBySeasonIdOrderByEpisodeNumberAsc(seasonId).size() + 1);

        Episode ep = new Episode();
        ep.setSeasonId(seasonId);
        ep.setSeriesId(season.getSeriesId());
        ep.setEpisodeNumber(nextNum);
        ep.setTitle(title.trim());
        ep.setDescription(trimOrNull(description));
        if (duration != null && !duration.isBlank()) ep.setDuration(duration.trim());
        ep.setOriginalLanguage(originalLanguage != null && !originalLanguage.isBlank() ? originalLanguage.trim() : "English");
        ep.setPublished(published != null ? published : Boolean.TRUE);
        ep.setProcessingStatus(videoFile != null && !videoFile.isEmpty() ? "UPLOADED" : "READY");
        ep.setProcessingProgress(videoFile != null && !videoFile.isEmpty() ? 10 : 100);
        ep = episodeRepo.save(ep);

        String assetKey = ep.mediaAssetKey();
        if (thumbnailFile != null && !thumbnailFile.isEmpty()) {
            String relThumb = storageService.storePoster(assetKey, thumbnailFile);
            String filename = Paths.get(relThumb).getFileName().toString();
            ep.setThumbnailUrl("/api/media-assets/" + assetKey + "/poster/" + filename);
        }

        if (videoFile != null && !videoFile.isEmpty()) {
            String relVideo = storageService.storeVideoSource(assetKey, videoFile);
            ep.setSourceFilePath(relVideo);
            ep.setOriginalFilename(videoFile.getOriginalFilename());
            ep.setSourceFileSize(videoFile.getSize());
            ep = episodeRepo.save(ep);
            Long epId = ep.getId();
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        processingService.processEpisodeAsync(epId);
                    }
                });
            } else {
                processingService.processEpisodeAsync(epId);
            }
        } else {
            ep = episodeRepo.save(ep);
        }

        syncSeriesCounts(season.getSeriesId());
        return toAdminEpisodeResponse(ep);
    }

    @Transactional
    public EpisodeResponse updateEpisode(Long episodeId, EpisodeUpdateRequest request) {
        Episode ep = episodeRepo.findById(episodeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
        if (request.episodeNumber() != null) ep.setEpisodeNumber(request.episodeNumber());
        if (request.title() != null && !request.title().isBlank()) ep.setTitle(request.title().trim());
        if (request.description() != null) ep.setDescription(trimOrNull(request.description()));
        if (request.duration() != null && !request.duration().isBlank()) ep.setDuration(request.duration().trim());
        if (request.originalLanguage() != null && !request.originalLanguage().isBlank()) {
            ep.setOriginalLanguage(request.originalLanguage().trim());
        }
        if (request.published() != null) ep.setPublished(request.published());
        if (request.introStartSeconds() != null) ep.setIntroStartSeconds(sanitizeTimestamp(request.introStartSeconds()));
        if (request.introEndSeconds() != null) ep.setIntroEndSeconds(sanitizeTimestamp(request.introEndSeconds()));
        if (request.recapStartSeconds() != null) ep.setRecapStartSeconds(sanitizeTimestamp(request.recapStartSeconds()));
        if (request.recapEndSeconds() != null) ep.setRecapEndSeconds(sanitizeTimestamp(request.recapEndSeconds()));
        if (request.creditsStartSeconds() != null) ep.setCreditsStartSeconds(sanitizeTimestamp(request.creditsStartSeconds()));
        ep.setUpdatedAt(Instant.now());
        ep = episodeRepo.save(ep);
        return toAdminEpisodeResponse(ep);
    }

    @Transactional
    public EpisodeResponse toggleEpisodePublish(Long episodeId) {
        Episode ep = episodeRepo.findById(episodeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
        ep.setPublished(!ep.isPublished());
        ep.setUpdatedAt(Instant.now());
        ep = episodeRepo.save(ep);
        return toAdminEpisodeResponse(ep);
    }

    @Transactional
    public EpisodeResponse getEpisodeDetailsForAdmin(Long episodeId) {
        Episode ep = episodeRepo.findById(episodeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
        return toAdminEpisodeResponse(ep);
    }

    @Transactional
    public void deleteEpisode(Long episodeId) {
        Episode ep = episodeRepo.findById(episodeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Episode not found"));
        processingService.deleteAllMediaAssets(ep.mediaAssetKey());
        episodeRepo.delete(ep);
        syncSeriesCounts(ep.getSeriesId());
    }

    // --- LIVE TV MANAGEMENT ---

    public List<AdminLiveChannelResponse> getAdminLiveChannels() {
        return channelRepo.findAllByOrderByIdAsc().stream()
                .map(c -> toAdminLiveChannelResponse(c, liveProgramRepo.findByChannelIdOrderByIdAsc(c.getId())))
                .toList();
    }

    @Transactional
    public AdminLiveChannelResponse createLiveChannel(LiveChannelRequest request) {
        long nextId = channelRepo.findAllByOrderByIdAsc().stream()
                .mapToLong(LiveChannel::getId).max().orElse(0L) + 1L;
        LiveChannel ch = new LiveChannel();
        ch.setId(nextId);
        applyLiveChannelFields(ch, request);
        ch = channelRepo.save(ch);
        recordActivity("tv", "Live Channel Added", ch.getName(), "text-emerald-400");
        return toAdminLiveChannelResponse(ch, List.of());
    }

    @Transactional
    public AdminLiveChannelResponse updateLiveChannel(Long id, LiveChannelRequest request) {
        LiveChannel ch = channelRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Live channel not found"));
        applyLiveChannelFields(ch, request);
        ch = channelRepo.save(ch);
        return toAdminLiveChannelResponse(ch, liveProgramRepo.findByChannelIdOrderByIdAsc(id));
    }

    @Transactional
    public void deleteLiveChannel(Long id) {
        if (!channelRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Live channel not found");
        }
        liveProgramRepo.deleteByChannelId(id);
        storageService.deleteMediaDirectory("live-" + id);
        channelRepo.deleteById(id);
    }

    @Transactional
    public AdminLiveChannelResponse uploadChannelLogo(Long id, MultipartFile logoFile) {
        LiveChannel ch = channelRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Live channel not found"));
        String assetKey = "live-" + id;
        String rel = storageService.storeEntityImage(assetKey, "logo", logoFile);
        String filename = Paths.get(rel).getFileName().toString();
        ch.setLogoUrl("/api/media-assets/" + assetKey + "/poster/" + filename);
        ch = channelRepo.save(ch);
        return toAdminLiveChannelResponse(ch, liveProgramRepo.findByChannelIdOrderByIdAsc(id));
    }

    @Transactional
    public LiveProgramResponse createLiveProgram(Long channelId, LiveProgramRequest request) {
        if (!channelRepo.existsById(channelId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Live channel not found");
        }
        if (Boolean.TRUE.equals(request.currentProgram())) {
            List<LiveProgram> existing = liveProgramRepo.findByChannelIdOrderByIdAsc(channelId);
            existing.forEach(p -> p.setCurrentProgram(false));
            liveProgramRepo.saveAll(existing);
        }
        LiveProgram p = new LiveProgram();
        p.setChannelId(channelId);
        p.setTitle(request.title().trim());
        p.setDescription(trimOrNull(request.description()));
        p.setCategory(trimOrNull(request.category()));
        p.setStartTime(request.startTime().trim());
        p.setEndTime(request.endTime().trim());
        p.setCurrentProgram(Boolean.TRUE.equals(request.currentProgram()));
        return DtoMapper.toLiveProgramResponse(liveProgramRepo.save(p));
    }

    @Transactional
    public LiveProgramResponse updateLiveProgram(Long programId, LiveProgramRequest request) {
        LiveProgram p = liveProgramRepo.findById(programId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Live program not found"));
        if (Boolean.TRUE.equals(request.currentProgram())) {
            List<LiveProgram> siblings = liveProgramRepo.findByChannelIdOrderByIdAsc(p.getChannelId());
            siblings.forEach(s -> s.setCurrentProgram(false));
            liveProgramRepo.saveAll(siblings);
        }
        p.setTitle(request.title().trim());
        p.setDescription(trimOrNull(request.description()));
        p.setCategory(trimOrNull(request.category()));
        p.setStartTime(request.startTime().trim());
        p.setEndTime(request.endTime().trim());
        if (request.currentProgram() != null) p.setCurrentProgram(request.currentProgram());
        return DtoMapper.toLiveProgramResponse(liveProgramRepo.save(p));
    }

    @Transactional
    public void deleteLiveProgram(Long programId) {
        if (!liveProgramRepo.existsById(programId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Live program not found");
        }
        liveProgramRepo.deleteById(programId);
    }

    // --- SPORTS MANAGEMENT ---

    public List<AdminSportsMatchResponse> getAdminSportsMatches() {
        return sportsRepo.findAllByOrderBySortOrderAsc().stream()
                .map(this::toAdminSportsMatchResponse)
                .toList();
    }

    @Transactional
    public SportsTournamentResponse createTournament(SportsTournamentRequest request) {
        SportsTournament t = new SportsTournament();
        t.setId("trn-" + System.currentTimeMillis());
        t.setName(request.name().trim());
        t.setSport(request.sport().trim());
        t.setSeason(trimOrNull(request.season()));
        t.setCountry(trimOrNull(request.country()));
        t.setDescription(trimOrNull(request.description()));
        t.setLogoUrl(trimOrNull(request.logoUrl()));
        return DtoMapper.toSportsTournamentResponse(tournamentRepo.save(t));
    }

    @Transactional
    public void deleteTournament(String id) {
        if (!tournamentRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Tournament not found");
        }
        tournamentRepo.deleteById(id);
    }

    @Transactional
    public SportsTeamResponse createTeam(SportsTeamRequest request) {
        SportsTeam t = new SportsTeam();
        t.setId("team-" + System.currentTimeMillis());
        t.setName(request.name().trim());
        t.setShortName(request.shortName().trim().toUpperCase());
        t.setSport(request.sport().trim());
        t.setCountry(trimOrNull(request.country()));
        t.setLogoUrl(trimOrNull(request.logoUrl()));
        return DtoMapper.toSportsTeamResponse(teamRepo.save(t));
    }

    @Transactional
    public void deleteTeam(String id) {
        if (!teamRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Team not found");
        }
        teamRepo.deleteById(id);
    }

    @Transactional
    public AdminSportsMatchResponse createSportsMatch(SportsMatchRequest request) {
        SportsEvent ev = new SportsEvent();
        ev.setId("match-" + System.currentTimeMillis());
        applySportsFields(ev, request);
        ev.setSortOrder((int) sportsRepo.count() + 1);
        ev = sportsRepo.save(ev);
        recordActivity("trophy", "Sports Match Added", ev.getTitle(), "text-amber-400");
        return toAdminSportsMatchResponse(ev);
    }

    @Transactional
    public AdminSportsMatchResponse updateSportsMatch(String id, SportsMatchRequest request) {
        SportsEvent ev = sportsRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Sports match not found"));
        applySportsFields(ev, request);
        ev = sportsRepo.save(ev);
        return toAdminSportsMatchResponse(ev);
    }

    @Transactional
    public void deleteSportsMatch(String id) {
        if (!sportsRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Sports match not found");
        }
        processingService.deleteAllMediaAssets("sport-" + id);
        sportsRepo.deleteById(id);
    }

    @Transactional
    public AdminSportsMatchResponse uploadMatchHighlight(String id, MultipartFile videoFile) {
        SportsEvent ev = sportsRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Sports match not found"));
        String assetKey = "sport-" + id;
        String relVideo = storageService.storeVideoSource(assetKey, videoFile);
        ev.setHighlightStatus("UPLOADED");
        ev = sportsRepo.save(ev);

        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    processingService.processSportsHighlightAsync(id, relVideo);
                }
            });
        } else {
            processingService.processSportsHighlightAsync(id, relVideo);
        }
        return toAdminSportsMatchResponse(ev);
    }

    public List<SportsEventResponse> syncExternalSports() {
        return externalSportsSyncService.syncExternalMatches();
    }

    // --- GAMES MANAGEMENT ---

    public List<GameResponse> getAdminGames() {
        return gameRepo.findAllByOrderBySortOrderAsc().stream()
                .map(DtoMapper::toGameResponse)
                .toList();
    }

    @Transactional
    public GameResponse createGame(GameRequest request) {
        GameItem g = new GameItem();
        g.setId("game-" + System.currentTimeMillis());
        applyGameFields(g, request);
        g.setSortOrder((int) gameRepo.count() + 1);
        g = gameRepo.save(g);
        recordActivity("game", "Game Added", g.getTitle(), "text-purple-400");
        return DtoMapper.toGameResponse(g);
    }

    @Transactional
    public GameResponse updateGame(String id, GameRequest request) {
        GameItem g = gameRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Game not found"));
        applyGameFields(g, request);
        g = gameRepo.save(g);
        return DtoMapper.toGameResponse(g);
    }

    @Transactional
    public GameResponse uploadGameThumbnail(String id, MultipartFile imageFile) {
        GameItem g = gameRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Game not found"));
        String assetKey = "game-" + id;
        String rel = storageService.storeEntityImage(assetKey, "thumb", imageFile);
        String filename = Paths.get(rel).getFileName().toString();
        g.setImage("/api/media-assets/" + assetKey + "/poster/" + filename);
        return DtoMapper.toGameResponse(gameRepo.save(g));
    }

    @Transactional
    public void deleteGame(String id) {
        if (!gameRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Game not found");
        }
        storageService.deleteMediaDirectory("game-" + id);
        gameRepo.deleteById(id);
    }

    // --- USERS, REAL ANALYTICS, PAYMENTS, SETTINGS ---

    public List<UserResponse> getUsers(String q) {
        String query = q != null ? q.trim().toLowerCase() : "";
        return userRepo.findAllByOrderByIdAsc().stream()
                .filter(u -> query.isEmpty() ||
                        (u.getName() + " " + u.getEmail() + " " + u.getPlan()).toLowerCase().contains(query))
                .map(u -> DtoMapper.toUserResponse(u, subscriptionRepo.findByUserId(u.getId()).orElse(null)))
                .toList();
    }

    @Transactional
    public UserResponse toggleUserStatus(Long id) {
        UserAccount user = userRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        user.setStatus("Active".equalsIgnoreCase(user.getStatus()) ? "Suspended" : "Active");
        user = userRepo.save(user);
        return DtoMapper.toUserResponse(user, subscriptionRepo.findByUserId(user.getId()).orElse(null));
    }

    @Transactional
    public void deleteUser(Long id) {
        if (!userRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "User not found");
        }
        profileRepo.deleteAll(profileRepo.findByUserIdOrderByDefaultProfileDescDbIdAsc(id));
        favoriteRepo.deleteAll(favoriteRepo.findByUserIdOrderByCreatedAtAsc(id));
        watchRepo.deleteAll(watchRepo.findByUserId(id));
        ratingRepo.deleteAll(ratingRepo.findByUserId(id));
        downloadRepo.deleteAll(downloadRepo.findByUserIdOrderByCreatedAtDesc(id));
        notificationRepo.deleteAll(notificationRepo.findByUserIdOrderByCreatedAtDesc(id));
        subscriptionRepo.findByUserId(id).ifPresent(subscriptionRepo::delete);
        parentalRepo.findByUserId(id).ifPresent(parentalRepo::delete);
        playbackPrefRepo.deleteByUserId(id);
        userRepo.deleteById(id);
    }

    public AnalyticsResponse getAnalytics(String range) {
        String resolvedRange = (range != null && !range.isBlank()) ? range.trim() : "7 days";
        int days = switch (resolvedRange) {
            case "90 days" -> 90;
            case "30 days" -> 30;
            default -> 7;
        };
        Instant cutoff = Instant.now().minusSeconds((long) days * 86400L);
        List<ProfileWatchRecord> records = watchRepo.findAll().stream()
                .filter(r -> r.getLastWatchedAt() != null && !r.getLastWatchedAt().isBefore(cutoff))
                .toList();

        long totalStreams = records.stream().mapToLong(ProfileWatchRecord::getWatchCount).sum();
        long newUsers = userRepo.findAllByOrderByIdAsc().stream()
                .filter(u -> u.getCreatedAt() != null && !u.getCreatedAt().isBefore(cutoff))
                .count();
        long completedCount = records.stream().filter(r -> r.getProgress() >= 85).count();
        int completionPct = records.isEmpty() ? 0 : (int) Math.round((completedCount * 100.0) / records.size());

        List<String> labels = new ArrayList<>();
        List<Integer> bars = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM/dd");
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        int bucketDays = Math.max(1, days / 7);

        for (int b = 6; b >= 0; b--) {
            LocalDate bucketEnd = today.minusDays((long) b * bucketDays);
            LocalDate bucketStart = bucketEnd.minusDays(bucketDays - 1L);
            Instant sInst = bucketStart.atStartOfDay().toInstant(ZoneOffset.UTC);
            Instant eInst = bucketEnd.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            int bucketStreams = (int) records.stream()
                    .filter(r -> !r.getLastWatchedAt().isBefore(sInst) && r.getLastWatchedAt().isBefore(eInst))
                    .mapToLong(ProfileWatchRecord::getWatchCount)
                    .sum();
            labels.add(bucketEnd.format(fmt));
            bars.add(bucketStreams);
        }

        return new AnalyticsResponse(
                resolvedRange,
                String.valueOf(totalStreams),
                String.valueOf(newUsers),
                completionPct + "%",
                bars,
                labels
        );
    }

    public List<AdminPaymentResponse> getPayments(String status) {
        List<PaymentTransaction> list = (status == null || status.isBlank() || "All".equalsIgnoreCase(status))
                ? paymentRepo.findAllByOrderByCreatedAtDesc()
                : paymentRepo.findByStatusOrderByCreatedAtDesc(status);
        return list.stream().map(DtoMapper::toAdminPaymentResponse).toList();
    }

    @Transactional
    public AdminPaymentResponse refundPayment(String id) {
        return DtoMapper.toAdminPaymentResponse(paymentService.refundPaymentForAdmin(id));
    }

    public PlatformSettingsResponse getSettings() {
        PlatformSettings settings = settingsRepo.findById(1L).orElseGet(PlatformSettings::new);
        return DtoMapper.toPlatformSettingsResponse(settings);
    }

    @Transactional
    public PlatformSettingsResponse updateSettings(UpdatePlatformSettingsRequest request) {
        PlatformSettings settings = settingsRepo.findById(1L).orElseGet(PlatformSettings::new);
        settings.setId(1L);
        if (request.registrationsOpen() != null) settings.setRegistrationsOpen(request.registrationsOpen());
        if (request.maintenanceMode() != null) settings.setMaintenanceMode(request.maintenanceMode());
        if (request.emailNotifications() != null) settings.setEmailNotifications(request.emailNotifications());
        settings = settingsRepo.save(settings);
        return DtoMapper.toPlatformSettingsResponse(settings);
    }

    // --- PRIVATE HELPERS ---

    private MediaItem requireMediaItem(String id) {
        return mediaRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Content item not found"));
    }

    private void syncSeriesCounts(String seriesId) {
        mediaRepo.findById(seriesId).ifPresent(series -> {
            List<Season> seasons = seasonRepo.findBySeriesIdOrderBySeasonNumberAsc(seriesId);
            List<Episode> eps = episodeRepo.findBySeriesIdOrderBySeasonIdAscEpisodeNumberAsc(seriesId);
            series.setSeasons(seasons.size());
            series.setEpisodes(eps.size());
            mediaRepo.save(series);
        });
    }

    private MediaAssetsResponse buildMediaAssetsResponse(String assetKey, MediaResponse mediaDto, MediaItem item) {
        List<PlayerQualityOption> qualities = qualityRepo.findByMediaIdOrderByHeightAsc(assetKey).stream()
                .map(q -> new PlayerQualityOption(
                        q.getId(), q.getQualityLabel(), q.getDisplayLabel(),
                        q.getWidth(), q.getHeight(), q.getBitrateKbps(), q.getCodec(), q.getStatus()))
                .toList();
        List<PlayerAudioOption> audios = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey).stream()
                .map(a -> new PlayerAudioOption(
                        a.getId(), a.getLanguageCode(), a.getLanguageName(), a.getTrackName(),
                        a.getCodec(), a.getChannels(), a.isOriginalTrack(), a.isDefaultTrack(), a.getStatus(),
                        a.isReadyForPlayback(),
                        a.isReadyForPlayback() ? "/api/playback/" + assetKey + "/hls/a_" + a.getId() + "/index.m3u8" : null,
                        a.getErrorMessage()))
                .toList();
        List<PlayerSubtitleOption> subs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(assetKey).stream()
                .map(s -> new PlayerSubtitleOption(
                        s.getId(), s.getLanguageCode(), s.getLanguageName(), s.getDisplayName(),
                        s.getSubtitleFormat(), s.isDefaultTrack(),
                        "/api/playback/" + assetKey + "/subtitles.vtt?lang=" + s.getLanguageCode()))
                .toList();
        boolean hlsReady = item.getMasterPlaylistPath() != null && "READY".equalsIgnoreCase(item.getProcessingStatus());
        return new MediaAssetsResponse(
                mediaDto,
                item.getOriginalLanguage(),
                item.getOriginalFilename(),
                item.getSourceFileSize(),
                item.getSourceWidth(),
                item.getSourceHeight(),
                item.getOriginalResolution(),
                item.getVideoCodec(),
                item.getAudioCodec(),
                item.getVideoBitrate(),
                item.getFrameRate(),
                item.getDurationSeconds(),
                item.getProcessingStatus() != null ? item.getProcessingStatus() : "READY",
                item.getProcessingProgress() != null ? item.getProcessingProgress() : 100,
                item.getProcessingError(),
                hlsReady,
                hlsReady ? "/api/playback/" + assetKey + "/hls/master.m3u8" : null,
                item.getCreatedAt(),
                item.getUpdatedAt(),
                qualities,
                audios,
                subs,
                item.getIntroStartSeconds(),
                item.getIntroEndSeconds(),
                item.getRecapStartSeconds(),
                item.getRecapEndSeconds(),
                item.getCreditsStartSeconds()
        );
    }

    private EpisodeResponse toAdminEpisodeResponse(Episode ep) {
        String key = ep.mediaAssetKey();
        boolean hlsReady = ep.getMasterPlaylistPath() != null && !ep.getMasterPlaylistPath().isBlank()
                && "READY".equalsIgnoreCase(ep.getProcessingStatus());
        List<PlayerQualityOption> qualities = qualityRepo.findByMediaIdOrderByHeightAsc(key).stream()
                .map(q -> new PlayerQualityOption(
                        q.getId(), q.getQualityLabel(), q.getDisplayLabel(),
                        q.getWidth(), q.getHeight(), q.getBitrateKbps(), q.getCodec(), q.getStatus()))
                .toList();
        List<PlayerAudioOption> audios = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(key).stream()
                .map(a -> new PlayerAudioOption(
                        a.getId(), a.getLanguageCode(), a.getLanguageName(), a.getTrackName(),
                        a.getCodec(), a.getChannels(), a.isOriginalTrack(), a.isDefaultTrack(), a.getStatus(),
                        a.isReadyForPlayback(),
                        a.isReadyForPlayback() ? "/api/episodes/" + ep.getId() + "/hls/a_" + a.getId() + "/index.m3u8" : null,
                        a.getErrorMessage()))
                .toList();
        List<PlayerSubtitleOption> subs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(key).stream()
                .map(s -> new PlayerSubtitleOption(
                        s.getId(), s.getLanguageCode(), s.getLanguageName(), s.getDisplayName(),
                        s.getSubtitleFormat(), s.isDefaultTrack(),
                        "/api/episodes/" + ep.getId() + "/subtitles.vtt?lang=" + s.getLanguageCode()))
                .toList();
        return new EpisodeResponse(
                ep.getId(), ep.getSeasonId(), ep.getSeriesId(), ep.getEpisodeNumber(), ep.getTitle(),
                ep.getDescription(), ep.getDuration(), ep.getDurationSeconds(), ep.getThumbnailUrl(),
                ep.getOriginalLanguage(), ep.getOriginalResolution(),
                ep.getProcessingStatus() != null ? ep.getProcessingStatus() : "READY",
                ep.getProcessingProgress() != null ? ep.getProcessingProgress() : 100,
                ep.getProcessingError(), hlsReady,
                hlsReady ? "/api/episodes/" + ep.getId() + "/hls/master.m3u8" : null,
                ep.isPublished(), 0, 0, qualities, audios, subs,
                ep.getIntroStartSeconds(), ep.getIntroEndSeconds(),
                ep.getRecapStartSeconds(), ep.getRecapEndSeconds(), ep.getCreditsStartSeconds()
        );
    }

    private AdminLiveChannelResponse toAdminLiveChannelResponse(LiveChannel ch, List<LiveProgram> programs) {
        return new AdminLiveChannelResponse(
                ch.getId(), ch.getName(), ch.getCategory(), ch.getViewers(), ch.getColor(),
                ch.isLive(), ch.getLanguage(), ch.getLogoUrl(),
                ch.getStreamFormat() != null ? ch.getStreamFormat() : "HLS",
                ch.getStreamUrl(), ch.isPublished(),
                programs.stream().map(DtoMapper::toLiveProgramResponse).toList()
        );
    }

    private AdminSportsMatchResponse toAdminSportsMatchResponse(SportsEvent s) {
        boolean hlReady = s.getHighlightPlaylistPath() != null && !s.getHighlightPlaylistPath().isBlank()
                && "READY".equalsIgnoreCase(s.getHighlightStatus());
        return new AdminSportsMatchResponse(
                s.getId(), s.getTitle(), s.getSport(), s.getLeague(), s.getTeams(), s.getStatus(),
                s.getScheduleTime(), s.getViewers(), s.getVenue(), s.getColor(),
                s.getTournamentId(), s.getHomeTeamId(), s.getAwayTeamId(), s.getScoreSummary(),
                s.getStreamUrl(), s.getHighlightStatus(),
                hlReady ? "/api/sports/matches/" + s.getId() + "/hls/master.m3u8" : null,
                s.getExternalMatchId(), s.getSourceProvider(), s.isPublished()
        );
    }

    private void applyLiveChannelFields(LiveChannel ch, LiveChannelRequest req) {
        ch.setName(req.name().trim());
        ch.setCategory(req.category().trim());
        ch.setLanguage(req.language() != null && !req.language().isBlank() ? req.language().trim() : "English");
        ch.setViewers(req.viewers() != null && !req.viewers().isBlank() ? req.viewers().trim() : "Live");
        ch.setColor(req.color() != null && !req.color().isBlank() ? req.color().trim() : "from-blue-900/70 to-slate-900");
        if (req.logoUrl() != null) {
            ch.setLogoUrl(trimOrNull(req.logoUrl()));
        }
        ch.setStreamFormat(req.streamFormat() != null && !req.streamFormat().isBlank() ? req.streamFormat().trim().toUpperCase() : "HLS");
        ch.setStreamUrl(trimOrNull(req.streamUrl()));
        ch.setLive(req.live() != null ? req.live() : Boolean.TRUE);
        ch.setPublished(req.published() != null ? req.published() : Boolean.TRUE);
    }

    private void applySportsFields(SportsEvent ev, SportsMatchRequest req) {
        ev.setTitle(req.title().trim());
        ev.setSport(req.sport().trim());
        ev.setLeague(req.league() != null && !req.league().isBlank() ? req.league().trim() : req.sport().trim());
        ev.setTeams(req.teams() != null && !req.teams().isBlank() ? req.teams().trim() : req.title().trim());
        ev.setStatus(req.status() != null && !req.status().isBlank() ? req.status().trim() : "Upcoming");
        ev.setScheduleTime(req.scheduleTime() != null && !req.scheduleTime().isBlank() ? req.scheduleTime().trim() : "Scheduled");
        ev.setViewers(req.viewers() != null && !req.viewers().isBlank() ? req.viewers().trim() : "Scheduled");
        ev.setVenue(req.venue() != null && !req.venue().isBlank() ? req.venue().trim() : "Stadium");
        ev.setColor(req.color() != null && !req.color().isBlank() ? req.color().trim() : "from-blue-900/60 to-slate-900");
        if (req.tournamentId() != null) ev.setTournamentId(trimOrNull(req.tournamentId()));
        if (req.homeTeamId() != null) ev.setHomeTeamId(trimOrNull(req.homeTeamId()));
        if (req.awayTeamId() != null) ev.setAwayTeamId(trimOrNull(req.awayTeamId()));
        ev.setScoreSummary(trimOrNull(req.scoreSummary()));
        ev.setStreamUrl(trimOrNull(req.streamUrl()));
        ev.setPublished(req.published() != null ? req.published() : Boolean.TRUE);
    }

    private void applyGameFields(GameItem g, GameRequest req) {
        g.setTitle(req.title().trim());
        g.setCategory(req.category().trim());
        g.setDescription(req.description().trim());
        g.setPlayers(req.players() != null && !req.players().isBlank() ? req.players().trim() : "Single / Co-op");
        if (req.image() != null) {
            g.setImage(req.image().trim());
        } else if (g.getImage() == null) {
            g.setImage("");
        }
        g.setAccent(req.accent() != null && !req.accent().isBlank() ? req.accent().trim() : "from-indigo-600/30 to-slate-900");
        g.setLaunchUrl(trimOrNull(req.launchUrl()));
        boolean avail = req.available() != null ? req.available() : Boolean.TRUE;
        g.setAvailable(avail);
        g.setAvailabilityStatus(req.availabilityStatus() != null && !req.availabilityStatus().isBlank()
                ? req.availabilityStatus().trim()
                : (avail ? "AVAILABLE" : "UNAVAILABLE"));
        g.setPublished(req.published() != null ? req.published() : Boolean.TRUE);
    }

    private void triggerAsyncProcessingAfterCommit(String mediaId) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    processingService.processUploadedMovieAsync(mediaId);
                }
            });
        } else {
            processingService.processUploadedMovieAsync(mediaId);
        }
    }

    private void recordActivity(String icon, String label, String sub, String color) {
        ActivityLog log = new ActivityLog();
        log.setIcon(icon);
        log.setLabel(label);
        log.setSub(sub);
        log.setTimeLabel("Just now");
        log.setColor(color);
        activityRepo.save(log);
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private String normalizeAccessTier(String value) {
        if (value == null || value.isBlank()) return "FREE";
        return "PREMIUM".equalsIgnoreCase(value.trim()) ? "PREMIUM" : "FREE";
    }

    private Integer sanitizeTimestamp(Integer value) {
        if (value == null || value < 0) return null;
        return value;
    }

    private void validatePublishWindow(Instant publishAt, Instant availableUntil) {
        if (publishAt != null && availableUntil != null && !availableUntil.isAfter(publishAt)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Availability ending must be after Publish date and time");
        }
    }

    private Instant parseOptionalInstant(String value) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        try {
            return Instant.parse(trimmed);
        } catch (Exception ignored) {
            try {
                return java.time.LocalDateTime.parse(trimmed)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toInstant();
            } catch (Exception ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid publishAt date/time format");
            }
        }
    }
}
