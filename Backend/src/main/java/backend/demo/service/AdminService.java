package backend.demo.service;

import backend.demo.dto.AdminDtos.*;
import backend.demo.dto.AuthDtos.UserResponse;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.DtoMapper;
import backend.demo.entity.*;
import backend.demo.exception.ApiException;
import backend.demo.repository.*;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AdminService {

    private static final Map<String, AnalyticsResponse> ANALYTICS_PRESETS = Map.of(
        "7 days", new AnalyticsResponse(
            "7 days", "184,320", "2,418", "74%",
            List.of(35, 54, 43, 76, 62, 88, 70),
            List.of("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")),
        "30 days", new AnalyticsResponse(
            "30 days", "842,610", "9,702", "78%",
            List.of(46, 58, 52, 72, 65, 92, 80),
            List.of("W1", "W2", "W3", "W4", "W5", "W6", "W7")),
        "90 days", new AnalyticsResponse(
            "90 days", "2.4M", "28,914", "81%",
            List.of(38, 51, 65, 58, 75, 86, 96),
            List.of("W1", "W2", "W3", "W4", "W5", "W6", "W7"))
    );

    private final MediaItemRepository mediaRepo;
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
    private final VideoQualityRepository qualityRepo;
    private final AudioTrackRepository audioRepo;
    private final SubtitleTrackRepository subtitleRepo;
    private final MediaStorageService storageService;
    private final MediaProcessingService processingService;

    public AdminService(
            MediaItemRepository mediaRepo,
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
            VideoQualityRepository qualityRepo,
            AudioTrackRepository audioRepo,
            SubtitleTrackRepository subtitleRepo,
            MediaStorageService storageService,
            MediaProcessingService processingService) {
        this.mediaRepo = mediaRepo;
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
        this.qualityRepo = qualityRepo;
        this.audioRepo = audioRepo;
        this.subtitleRepo = subtitleRepo;
        this.storageService = storageService;
        this.processingService = processingService;
    }

    public DashboardResponse getDashboard() {
        long userCount = userRepo.count();
        long streamCount = watchRepo.findAll().stream().mapToLong(ProfileWatchRecord::getWatchCount).sum();
        int paidRevenue = paymentRepo.findByStatusOrderByCreatedAtDesc("Paid").stream()
                .mapToInt(PaymentTransaction::getAmountValue)
                .sum();

        List<DashboardStat> stats = List.of(
                new DashboardStat("Total Users", String.valueOf(userCount), "+12%"),
                new DashboardStat("Total Streams", String.valueOf(Math.max(streamCount, 0)), "+18%"),
                new DashboardStat("Revenue", "₹" + paidRevenue, "+30%")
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
        String type = (request.type() != null && !request.type().isBlank()) ? request.type().trim() : "Movie";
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
        item.setType("Web Series".equalsIgnoreCase(type) ? "Series" : type);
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
        item.setProgress(0);
        item.setInCatalog(true);
        item.setPublished(Boolean.TRUE.equals(request.published()));
        item.setProcessingStatus("READY");
        item.setProcessingProgress(100);
        item.setUpdatedAt(Instant.now());

        if ("Series".equalsIgnoreCase(item.getType())) {
            item.setSeasons(request.seasons() != null ? request.seasons() : 1);
            item.setEpisodes(request.episodes() != null ? request.episodes() : 8);
            item.setSeriesStatus(request.seriesStatus() != null && !request.seriesStatus().isBlank()
                    ? request.seriesStatus().trim()
                    : "Completed");
        }

        item = mediaRepo.save(item);

        ActivityLog log = new ActivityLog();
        log.setIcon("movie");
        log.setLabel("Movie".equalsIgnoreCase(item.getType()) ? "New Movie Added" : "New Series Added");
        log.setSub(item.getTitle());
        log.setTimeLabel("Just now");
        log.setColor("text-blue-400");
        activityRepo.save(log);

        return DtoMapper.toMediaResponse(item);
    }

    @Transactional
    public MediaResponse togglePublish(String id) {
        MediaItem item = mediaRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Content item not found"));
        item.setPublished(!item.isPublished());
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
            Boolean published) {
        if (title == null || title.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Movie title is required");
        }
        String resolvedOrigLang = (originalLanguage != null && !originalLanguage.isBlank())
                ? originalLanguage.trim()
                : "Telugu";
        List<String> langList = (languages != null && !languages.isEmpty())
                ? languages.stream().map(String::trim).filter(s -> !s.isEmpty()).toList()
                : List.of(resolvedOrigLang);

        CreateContentRequest baseReq = new CreateContentRequest(
                title.trim(), type, genre, description, year, resolvedOrigLang, langList, rating,
                durationMinutes, null, seasons, episodes, episodeDurationMinutes, seriesStatus,
                imageUrl, published != null ? published : Boolean.TRUE
        );
        MediaResponse created = createContent(baseReq);
        MediaItem item = mediaRepo.findById(created.id())
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to persist movie"));

        if (posterFile != null && !posterFile.isEmpty()) {
            String posterRel = storageService.storePoster(item.getId(), posterFile);
            String filename = Paths.get(posterRel).getFileName().toString();
            item.setImage("/api/media-assets/" + item.getId() + "/poster/" + filename);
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
    public MediaAssetsResponse updateContentMetadata(String id, UpdateContentRequest request) {
        MediaItem item = requireMediaItem(id);
        if (request.title() != null && !request.title().isBlank()) item.setTitle(request.title().trim());
        if (request.genre() != null && !request.genre().isBlank()) item.setGenre(request.genre().trim());
        if (request.description() != null) item.setDescription(request.description().trim());
        if (request.year() != null) item.setYear(request.year());
        if (request.originalLanguage() != null && !request.originalLanguage().isBlank()) {
            item.setOriginalLanguage(request.originalLanguage().trim());
        }
        if (request.rating() != null && !request.rating().isBlank()) item.setRating(request.rating().trim());
        if (request.published() != null) item.setPublished(request.published());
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
        List<PlayerQualityOption> qualities = qualityRepo.findByMediaIdOrderByHeightAsc(id).stream()
                .map(q -> new PlayerQualityOption(
                        q.getId(), q.getQualityLabel(), q.getDisplayLabel(),
                        q.getWidth(), q.getHeight(), q.getBitrateKbps(), q.getCodec(), q.getStatus()))
                .toList();
        List<PlayerAudioOption> audios = audioRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(id).stream()
                .map(a -> new PlayerAudioOption(
                        a.getId(), a.getLanguageCode(), a.getLanguageName(), a.getTrackName(),
                        a.getCodec(), a.getChannels(), a.isOriginalTrack(), a.isDefaultTrack(), a.getStatus()))
                .toList();
        List<PlayerSubtitleOption> subs = subtitleRepo.findByMediaIdOrderByDefaultTrackDescIdAsc(id).stream()
                .map(s -> new PlayerSubtitleOption(
                        s.getId(), s.getLanguageCode(), s.getLanguageName(), s.getDisplayName(),
                        s.getSubtitleFormat(), s.isDefaultTrack(),
                        "/api/playback/" + id + "/subtitles.vtt?lang=" + s.getLanguageCode()))
                .toList();
        boolean hlsReady = item.getMasterPlaylistPath() != null && "READY".equalsIgnoreCase(item.getProcessingStatus());
        return new MediaAssetsResponse(
                DtoMapper.toMediaResponse(item),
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
                hlsReady ? "/api/playback/" + id + "/hls/master.m3u8" : null,
                item.getCreatedAt(),
                item.getUpdatedAt(),
                qualities,
                audios,
                subs
        );
    }

    @Transactional
    public void deleteContent(String id) {
        if (!mediaRepo.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Content item not found");
        }
        favoriteRepo.deleteByMediaId(id);
        watchRepo.deleteByMediaId(id);
        ratingRepo.deleteByMediaId(id);
        downloadRepo.deleteByMediaId(id);
        processingService.deleteAllMediaAssets(id);
        mediaRepo.deleteById(id);
    }

    private MediaItem requireMediaItem(String id) {
        return mediaRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Content item not found"));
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
        userRepo.deleteById(id);
    }

    public AnalyticsResponse getAnalytics(String range) {
        String key = (range != null && ANALYTICS_PRESETS.containsKey(range)) ? range : "30 days";
        return ANALYTICS_PRESETS.get(key);
    }

    public List<AdminPaymentResponse> getPayments(String status) {
        List<PaymentTransaction> list = (status == null || status.isBlank() || "All".equalsIgnoreCase(status))
                ? paymentRepo.findAllByOrderByCreatedAtDesc()
                : paymentRepo.findByStatusOrderByCreatedAtDesc(status);
        return list.stream().map(DtoMapper::toAdminPaymentResponse).toList();
    }

    @Transactional
    public AdminPaymentResponse refundPayment(String id) {
        PaymentTransaction tx = paymentRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
        tx.setStatus("Refunded");
        tx = paymentRepo.save(tx);
        return DtoMapper.toAdminPaymentResponse(tx);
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
}
