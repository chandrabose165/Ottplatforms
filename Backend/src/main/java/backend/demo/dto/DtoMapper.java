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
        String membership = (activeSub != null && activeSub.isActive() && activeSub.getExpiresAt() > System.currentTimeMillis())
                ? activeSub.getPlanName()
                : (user.getPlan() != null && !"FREE".equalsIgnoreCase(user.getPlan()) ? user.getPlan() : "FREE");
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPlan(),
                membership,
                user.getStatus(),
                user.getRole()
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
                && "READY".equalsIgnoreCase(m.getProcessingStatus());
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
                hlsReady
        );
    }

    public static PlanResponse toPlanResponse(SubscriptionPlan plan) {
        return new PlanResponse(
                plan.getId(),
                plan.getName(),
                plan.getPrice(),
                plan.getPriceAmount(),
                plan.getPeriod(),
                plan.getQuality(),
                plan.getDevices(),
                List.copyOf(plan.getFeatures()),
                plan.getColor(),
                plan.isHighlight(),
                plan.getBadge()
        );
    }

    public static ActiveSubscriptionResponse toActiveSubscriptionResponse(
            UserSubscription sub, SubscriptionPlan plan) {
        if (sub == null || !sub.isActive() || sub.getExpiresAt() <= System.currentTimeMillis()) {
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
                true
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
                g.getAccent()
        );
    }

    public static LiveChannelResponse toLiveChannelResponse(LiveChannel c) {
        return new LiveChannelResponse(
                c.getId(),
                c.getName(),
                c.getCategory(),
                c.getViewers(),
                c.getColor(),
                c.isLive()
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
                p.getPaymentMethod()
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
