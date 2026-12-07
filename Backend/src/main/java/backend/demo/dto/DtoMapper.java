package backend.demo.dto;

import backend.demo.dto.AdminDtos.ActivityItem;
import backend.demo.dto.AdminDtos.AdminPaymentResponse;
import backend.demo.dto.AdminDtos.PlatformSettingsResponse;
import backend.demo.dto.AuthDtos.PreferencesResponse;
import backend.demo.dto.AuthDtos.ProfileResponse;
import backend.demo.dto.AuthDtos.UserResponse;
import backend.demo.dto.CatalogDtos.GameResponse;
import backend.demo.dto.CatalogDtos.LiveChannelResponse;
import backend.demo.dto.CatalogDtos.MediaResponse;
import backend.demo.dto.SubscriptionDtos.ActiveSubscriptionResponse;
import backend.demo.dto.SubscriptionDtos.PlanResponse;
import backend.demo.entity.*;
import java.util.List;

public final class DtoMapper {
    private DtoMapper() {}

    public static UserResponse toUserResponse(UserAccount user, UserSubscription activeSub) {
        String membership = (activeSub != null && activeSub.isCurrentlyEntitled(java.time.Instant.now()))
                ? activeSub.getPlanName()
                : (user.getPlan() != null && !"FREE".equalsIgnoreCase(user.getPlan()) && activeSub == null
                        ? user.getPlan()
                        : "FREE");
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPlan(),
                membership,
                user.getStatus(),
                user.getRole(),
                user.getPhone()
        );
    }

    public static ProfileResponse toProfileResponse(UserProfile p) {
        return new ProfileResponse(
                p.getProfileId(),
                p.getLabel(),
                p.getDescription(),
                p.getIcon(),
                p.getAvatar(),
                p.getAccent(),
                p.isDefaultProfile()
        );
    }

    public static PreferencesResponse toPreferencesResponse(UserAccount u) {
        return new PreferencesResponse(u.isAutoplay(), u.isNotifications(), u.isDataSaver());
    }

    public static MediaResponse toMediaResponse(MediaItem m) {
        return toMediaResponse(m, m.getProgress() != null ? m.getProgress() : 0, false);
    }

    public static MediaResponse toMediaResponse(MediaItem m, int effectiveProgress, boolean useFeaturedImage) {
        String img = useFeaturedImage && m.getFeaturedImage() != null ? m.getFeaturedImage() : m.getImage();
        boolean hlsReady = m.getMasterPlaylistPath() != null && !m.getMasterPlaylistPath().isBlank()
                && !"FAILED".equalsIgnoreCase(m.getProcessingStatus())
                && !"NO_VIDEO".equalsIgnoreCase(m.getProcessingStatus());
        return new MediaResponse(
                m.getId(),
                m.getTitle(),
                m.getSubtitle(),
                m.getDescription(),
                m.getGenre(),
                List.copyOf(m.getLanguages()),
                m.getYear(),
                m.getRating(),
                m.getImdb(),
                m.getType(),
                m.getDuration(),
                effectiveProgress,
                img,
                m.getBadge(),
                List.copyOf(m.getTags()),
                m.isFeatured(),
                m.isPublished(),
                m.getSeasons(),
                m.getEpisodes(),
                m.getSeriesStatus(),
                m.getOriginalLanguage(),
                m.getOriginalResolution(),
                m.getProcessingStatus() != null ? m.getProcessingStatus() : "READY",
                m.getProcessingProgress() != null ? m.getProcessingProgress() : 100,
                hlsReady,
                m.getCountry(),
                m.getAgeRating() != null ? m.getAgeRating() : "UA 13+",
                m.isKidsFriendly(),
                m.getContentCategory(),
                m.getTargetAgeGroup(),
                m.getBackdropUrl(),
                m.getTrailerUrl(),
                m.getThumbnailUrl(),
                m.getAccessTier() != null ? m.getAccessTier() : "FREE",
                m.getPurchasePrice(),
                m.getRentalPrice(),
                m.getRentalHours(),
                m.getPublishAt(),
                m.getAvailableUntil()
        );
    }

    public static PlanResponse toPlanResponse(SubscriptionPlan plan) {
        return new PlanResponse(
                plan.getId(),
                plan.getName(),
                plan.getPrice(),
                plan.getPriceAmount(),
                plan.getQuarterlyPriceAmount(),
                plan.getYearlyPriceAmount(),
                plan.getPeriod(),
                plan.getQuality(),
                plan.getMaxVideoQuality(),
                plan.getDevices(),
                plan.getMaxScreens(),
                plan.isAdsFree(),
                plan.isDownloadsAllowed(),
                List.copyOf(plan.getFeatures()),
                plan.getColor(),
                plan.isHighlight(),
                plan.getBadge()
        );
    }

    public static ActiveSubscriptionResponse toActiveSubscriptionResponse(
            UserSubscription sub, SubscriptionPlan plan) {
        if (sub == null || !sub.isCurrentlyEntitled(java.time.Instant.now())) {
            return null;
        }
        return toSubscriptionSnapshotResponse(sub, plan, true);
    }

    public static ActiveSubscriptionResponse toSubscriptionSnapshotResponse(
            UserSubscription sub, SubscriptionPlan plan, boolean entitled) {
        if (sub == null) {
            return null;
        }
        return new ActiveSubscriptionResponse(
                sub.getPlanId(),
                sub.getPlanName(),
                sub.getPrice(),
                sub.getPeriod(),
                sub.getQuality(),
                sub.getDevices(),
                plan != null ? List.copyOf(plan.getFeatures()) : List.of(),
                plan != null ? plan.getColor() : "from-blue-700 to-blue-900",
                plan != null && plan.isHighlight(),
                plan != null ? plan.getBadge() : null,
                sub.getPaymentMethod(),
                sub.getExpiresAt(),
                entitled,
                sub.getStatus(),
                sub.getBillingCycle(),
                sub.isAutoRenew(),
                sub.isCancelAtPeriodEnd(),
                sub.getNextBillingAt(),
                sub.getGracePeriodEndsAt(),
                sub.getCancelledAt(),
                sub.getRazorpaySubscriptionId(),
                sub.getRazorpayMode()
        );
    }

    public static GameResponse toGameResponse(GameItem g) {
        return new GameResponse(
                g.getId(),
                g.getTitle(),
                g.getCategory(),
                g.getDescription(),
                g.getPlayers(),
                g.getImage(),
                g.getAccent(),
                g.getLaunchUrl(),
                g.isAvailable(),
                g.getAvailabilityStatus() != null ? g.getAvailabilityStatus() : (g.isAvailable() ? "AVAILABLE" : "UNAVAILABLE"),
                g.isPublished()
        );
    }

    public static CatalogDtos.LiveProgramResponse toLiveProgramResponse(LiveProgram p) {
        return new CatalogDtos.LiveProgramResponse(
                p.getId(),
                p.getChannelId(),
                p.getTitle(),
                p.getDescription(),
                p.getCategory(),
                p.getStartTime(),
                p.getEndTime(),
                p.isCurrentProgram()
        );
    }

    public static LiveChannelResponse toLiveChannelResponse(LiveChannel c) {
        return toLiveChannelResponse(c, List.of());
    }

    public static LiveChannelResponse toLiveChannelResponse(LiveChannel c, List<LiveProgram> programs) {
        List<CatalogDtos.LiveProgramResponse> mapped = programs.stream()
                .map(DtoMapper::toLiveProgramResponse)
                .toList();
        CatalogDtos.LiveProgramResponse current = mapped.stream()
                .filter(CatalogDtos.LiveProgramResponse::currentProgram)
                .findFirst()
                .orElse(mapped.isEmpty() ? null : mapped.get(0));
        List<CatalogDtos.LiveProgramResponse> upcoming = mapped.stream()
                .filter(p -> current == null || !p.id().equals(current.id()))
                .toList();
        return new LiveChannelResponse(
                c.getId(),
                c.getName(),
                c.getCategory(),
                c.getViewers(),
                c.getColor(),
                c.isLive(),
                c.getLanguage(),
                c.getLogoUrl(),
                c.getStreamFormat() != null ? c.getStreamFormat() : "HLS",
                c.isPublished(),
                current,
                upcoming
        );
    }

    public static CatalogDtos.SportsTournamentResponse toSportsTournamentResponse(SportsTournament t) {
        return new CatalogDtos.SportsTournamentResponse(
                t.getId(), t.getName(), t.getSport(), t.getSeason(), t.getCountry(), t.getDescription(), t.getLogoUrl()
        );
    }

    public static CatalogDtos.SportsTeamResponse toSportsTeamResponse(SportsTeam t) {
        return new CatalogDtos.SportsTeamResponse(
                t.getId(), t.getName(), t.getShortName(), t.getSport(), t.getCountry(), t.getLogoUrl()
        );
    }

    public static FeatureDtos.SportsEventResponse toSportsEventResponse(SportsEvent s) {
        boolean hlReady = s.getHighlightPlaylistPath() != null && !s.getHighlightPlaylistPath().isBlank()
                && "READY".equalsIgnoreCase(s.getHighlightStatus());
        boolean hasLive = s.getStreamUrl() != null && !s.getStreamUrl().isBlank();
        return new FeatureDtos.SportsEventResponse(
                s.getId(),
                s.getTitle(),
                s.getSport(),
                s.getLeague(),
                s.getTeams(),
                s.getStatus(),
                s.getScheduleTime(),
                s.getViewers(),
                s.getVenue(),
                s.getColor(),
                s.getTournamentId(),
                s.getHomeTeamId(),
                s.getAwayTeamId(),
                s.getScoreSummary(),
                hlReady,
                s.getHighlightStatus(),
                hlReady ? "/api/sports/matches/" + s.getId() + "/hls/master.m3u8" : null,
                hasLive,
                s.getExternalMatchId(),
                s.getSourceProvider(),
                s.isPublished()
        );
    }

    public static AdminPaymentResponse toAdminPaymentResponse(PaymentTransaction p) {
        return new AdminPaymentResponse(
                p.getId(),
                p.getCustomer(),
                p.getPlan(),
                p.getAmount(),
                p.getDate(),
                p.getStatus(),
                p.getPaymentMethod(),
                p.getAmountPaise(),
                p.getRefundedAmountPaise(),
                p.getRazorpayPaymentId(),
                p.getRefundId(),
                p.getRazorpayMode()
        );
    }

    public static PlatformSettingsResponse toPlatformSettingsResponse(PlatformSettings s) {
        return new PlatformSettingsResponse(
                s.isRegistrationsOpen(),
                s.isMaintenanceMode(),
                s.isEmailNotifications()
        );
    }

    public static ActivityItem toActivityItem(ActivityLog log) {
        return new ActivityItem(
                log.getIcon(),
                log.getLabel(),
                log.getSub(),
                log.getTimeLabel(),
                log.getColor()
        );
    }
}
