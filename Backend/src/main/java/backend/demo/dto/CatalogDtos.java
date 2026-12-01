package backend.demo.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class CatalogDtos {
    private CatalogDtos() {}

    public record MediaResponse(
        String id,
        String title,
        String subtitle,
        String description,
        String genre,
        List<String> languages,
        Integer year,
        String rating,
        String imdb,
        String type,
        String duration,
        Integer progress,
        String image,
        String badge,
        List<String> tags,
        boolean featured,
        boolean published,
        Integer seasons,
        Integer episodes,
        String seriesStatus,
        String originalLanguage,
        String originalResolution,
        String processingStatus,
        Integer processingProgress,
        boolean hlsAvailable
    ) {}

    public record HomeResponse(
        List<MediaResponse> featuredTitles,
        List<MediaResponse> catalog,
        List<MediaResponse> continueWatching,
        List<MediaResponse> mostWatched,
        List<MediaResponse> trending,
        List<MediaResponse> topRated,
        List<MediaResponse> topTenMovies,
        List<SubscriptionDtos.PlanResponse> subscriptionPlans
    ) {}

    public record GameResponse(
        String id,
        String title,
        String category,
        String description,
        String players,
        String image,
        String accent
    ) {}

    public record LiveChannelResponse(
        Long id,
        String name,
        String category,
        String viewers,
        String color,
        boolean live
    ) {}

    public record CreateProfileRequest(
        @Size(max = 24, message = "Nickname must be at most 24 characters")
        String label,
        @Size(max = 24, message = "Nickname must be at most 24 characters")
        String name,
        String avatar
    ) {
        public String resolvedLabel() {
            if (label != null && !label.trim().isEmpty()) return label.trim();
            if (name != null && !name.trim().isEmpty()) return name.trim();
            return "";
        }
    }

    public record FavoriteToggleRequest(
        String mediaId
    ) {}

    public record FavoritesResponse(
        List<String> favoriteIds,
        List<MediaResponse> items
    ) {}

    public record StartPlaybackRequest(
        String profileId,
        String mediaId
    ) {}

    public record UpdatePlaybackProgressRequest(
        String profileId,
        @Min(0) Integer elapsedSeconds,
        @Min(0) @Max(100) Integer progress,
        String quality,
        String audio,
        String subs
    ) {}

    public record PlaybackStateResponse(
        String mediaId,
        String profileId,
        int watchCount,
        int progress,
        int elapsedSeconds,
        String quality,
        String audio,
        String subs,
        boolean hasSubscription,
        int previewLimitSeconds,
        boolean previewExpired
    ) {}

    public record UpdatePlaybackTracksRequest(
        String profileId,
        String quality,
        String audio,
        String subs
    ) {}

    public record QualityStreamInfo(
        String quality,
        String resolution,
        String bitrateMbps,
        String format,
        String streamUrl
    ) {}

    public record AudioTrackInfo(
        String language,
        String codec,
        String channels,
        String label,
        String trackUrl
    ) {}

    public record SubtitleCue(
        int startSeconds,
        int endSeconds,
        String text
    ) {}

    public record SubtitleTrackInfo(
        String language,
        String format,
        boolean enabled,
        String subtitleUrl,
        List<SubtitleCue> cues
    ) {}

    public record PlayerQualityOption(
        Long id,
        String qualityLabel,
        String displayLabel,
        int width,
        int height,
        int bitrateKbps,
        String codec,
        String status
    ) {}

    public record PlayerAudioOption(
        Long id,
        String languageCode,
        String languageName,
        String trackName,
        String codec,
        String channels,
        boolean originalTrack,
        boolean defaultTrack,
        String status
    ) {}

    public record PlayerSubtitleOption(
        Long id,
        String languageCode,
        String languageName,
        String displayName,
        String subtitleFormat,
        boolean defaultTrack,
        String subtitleUrl
    ) {}

    public record PlaybackStreamResponse(
        String mediaId,
        String title,
        String profileId,
        int watchCount,
        int progress,
        int elapsedSeconds,
        boolean hasSubscription,
        int previewLimitSeconds,
        boolean previewExpired,
        boolean hlsAvailable,
        String masterPlaylistUrl,
        String processingStatus,
        String selectedQuality,
        QualityStreamInfo qualityInfo,
        List<String> availableQualities,
        List<PlayerQualityOption> qualities,
        String selectedAudio,
        AudioTrackInfo audioInfo,
        List<String> availableAudioLanguages,
        List<PlayerAudioOption> audioTracks,
        String selectedSubtitles,
        SubtitleTrackInfo subtitleInfo,
        List<String> availableSubtitles,
        List<PlayerSubtitleOption> subtitleTracks
    ) {}

    public record RateMediaRequest(
        @Min(value = 1, message = "Rating must be between 1 and 5")
        @Max(value = 5, message = "Rating must be between 1 and 5")
        int rating
    ) {}

    public record MediaRatingResponse(
        String mediaId,
        int rating
    ) {}

    public record UpdatePreferencesRequest(
        Boolean autoplay,
        Boolean notifications,
        Boolean dataSaver
    ) {}
}
