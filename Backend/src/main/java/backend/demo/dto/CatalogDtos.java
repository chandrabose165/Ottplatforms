package backend.demo.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class CatalogDtos {
    private CatalogDtos() {
    }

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
            boolean hlsAvailable,
            String country,
            String ageRating,
            boolean kidsFriendly,
            String contentCategory,
            String targetAgeGroup,
            String backdropUrl,
            String trailerUrl,
            String thumbnailUrl,
            String accessTier,
            Integer purchasePrice,
            Integer rentalPrice,
            Integer rentalHours,
            Instant publishAt,
            Instant availableUntil) {
    }

    public record HomeResponse(
            List<MediaResponse> featuredTitles,
            List<MediaResponse> catalog,
            List<MediaResponse> continueWatching,
            List<MediaResponse> mostWatched,
            List<MediaResponse> trending,
            List<MediaResponse> topRated,
            List<MediaResponse> topTenMovies,
            List<SubscriptionDtos.PlanResponse> subscriptionPlans) {
    }

    public record GameResponse(
            String id,
            String title,
            String category,
            String description,
            String players,
            String image,
            String accent,
            String launchUrl,
            boolean available,
            String availabilityStatus,
            boolean published) {
    }

    public record GameHistoryResponse(
            String gameId,
            String title,
            String category,
            String image,
            String launchUrl,
            boolean available,
            int playCount,
            java.time.Instant lastPlayedAt) {
    }

    public record LiveProgramResponse(
            Long id,
            Long channelId,
            String title,
            String description,
            String category,
            String startTime,
            String endTime,
            boolean currentProgram) {
    }

    public record LiveChannelResponse(
            Long id,
            String name,
            String category,
            String viewers,
            String color,
            boolean live,
            String language,
            String logoUrl,
            String streamFormat,
            boolean published,
            LiveProgramResponse currentProgram,
            List<LiveProgramResponse> upcomingPrograms) {
    }

    public record EpisodeResponse(
            Long id,
            Long seasonId,
            String seriesId,
            Integer episodeNumber,
            String title,
            String description,
            String duration,
            Integer durationSeconds,
            String thumbnailUrl,
            String originalLanguage,
            String originalResolution,
            String processingStatus,
            Integer processingProgress,
            String processingError,
            boolean hlsAvailable,
            String masterPlaylistUrl,
            boolean published,
            Integer progress,
            Integer elapsedSeconds,
            List<PlayerQualityOption> qualities,
            List<PlayerAudioOption> audioTracks,
            List<PlayerSubtitleOption> subtitleTracks,
            Integer introStartSeconds,
            Integer introEndSeconds,
            Integer recapStartSeconds,
            Integer recapEndSeconds,
            Integer creditsStartSeconds) {
    }

    public record SeasonResponse(
            Long id,
            String seriesId,
            Integer seasonNumber,
            String title,
            String description,
            Integer releaseYear,
            boolean published,
            List<EpisodeResponse> episodes) {
    }

    public record SeriesDetailsResponse(
            MediaResponse series,
            List<SeasonResponse> seasons,
            EpisodeResponse continueWatchingEpisode,
            List<MediaResponse> similar) {
    }

    public record EpisodePlaybackStreamResponse(
            Long episodeId,
            Long seasonId,
            Integer seasonNumber,
            Integer episodeNumber,
            String seriesId,
            String seriesTitle,
            String episodeTitle,
            String profileId,
            int progress,
            int elapsedSeconds,
            boolean hasSubscription,
            boolean hlsAvailable,
            String masterPlaylistUrl,
            String processingStatus,
            Long nextEpisodeId,
            Integer nextSeasonNumber,
            Integer nextEpisodeNumber,
            String nextEpisodeTitle,
            String selectedQuality,
            List<String> availableQualities,
            List<PlayerQualityOption> qualities,
            String selectedAudio,
            List<String> availableAudioLanguages,
            List<PlayerAudioOption> audioTracks,
            String selectedSubtitles,
            List<String> availableSubtitles,
            List<PlayerSubtitleOption> subtitleTracks,
            boolean accessGranted,
            boolean requiresPayment,
            String accessTier,
            Integer purchasePrice,
            Integer rentalPrice,
            Integer rentalHours,
            Integer durationSeconds,
            String nextEpisodeThumbnailUrl,
            String nextEpisodeDuration,
            Integer introStartSeconds,
            Integer introEndSeconds,
            Integer recapStartSeconds,
            Integer recapEndSeconds,
            Integer creditsStartSeconds) {
    }

    public record SportsTournamentResponse(
            String id,
            String name,
            String sport,
            String season,
            String country,
            String description,
            String logoUrl) {
    }

    public record SportsTeamResponse(
            String id,
            String name,
            String shortName,
            String sport,
            String country,
            String logoUrl) {
    }

    public record SportsHighlightStreamResponse(
            String eventId,
            String title,
            String sport,
            String status,
            boolean hasLiveStream,
            String liveStreamUrl,
            boolean highlightAvailable,
            String highlightStatus,
            String highlightPlaylistUrl,
            List<PlayerQualityOption> qualities) {
    }

    public record ExternalSportsStatusResponse(
            boolean cricketConfigured,
            boolean footballConfigured,
            String message) {
    }

    public record CreateProfileRequest(
            @Size(max = 24, message = "Nickname must be at most 24 characters") String label,
            @Size(max = 24, message = "Nickname must be at most 24 characters") String name,
            String avatar) {
        public String resolvedLabel() {
            if (label != null && !label.trim().isEmpty())
                return label.trim();
            if (name != null && !name.trim().isEmpty())
                return name.trim();
            return "";
        }
    }

    public record FavoriteToggleRequest(
            String mediaId) {
    }

    public record FavoritesResponse(
            List<String> favoriteIds,
            List<MediaResponse> items) {
    }

    public record StartPlaybackRequest(
            String profileId,
            String mediaId) {
    }

    public record UpdatePlaybackProgressRequest(
            String profileId,
            @Min(0) Integer elapsedSeconds,
            @Min(0) @Max(100) Integer progress,
            String quality,
            String audio,
            String subs) {
    }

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
            boolean previewExpired) {
    }

    public record UpdatePlaybackTracksRequest(
            String profileId,
            String quality,
            String audio,
            String subs) {
    }

    public record QualityStreamInfo(
            String quality,
            String resolution,
            String bitrateMbps,
            String format,
            String streamUrl) {
    }

    public record AudioTrackInfo(
            String language,
            String codec,
            String channels,
            String label,
            String trackUrl) {
    }

    public record SubtitleCue(
            int startSeconds,
            int endSeconds,
            String text) {
    }

    public record SubtitleTrackInfo(
            String language,
            String format,
            boolean enabled,
            String subtitleUrl,
            List<SubtitleCue> cues) {
    }

    public record PlayerQualityOption(
            Long id,
            String qualityLabel,
            String displayLabel,
            int width,
            int height,
            int bitrateKbps,
            String codec,
            String status) {
    }

    public record PlayerAudioOption(
            Long id,
            String languageCode,
            String languageName,
            String trackName,
            String codec,
            String channels,
            boolean originalTrack,
            boolean defaultTrack,
            String status,
            boolean available,
            String audioPlaylistUrl,
            String errorMessage) {
        public PlayerAudioOption(
                Long id,
                String languageCode,
                String languageName,
                String trackName,
                String codec,
                String channels,
                boolean originalTrack,
                boolean defaultTrack,
                String status) {
            this(id, languageCode, languageName, trackName, codec, channels, originalTrack, defaultTrack, status,
                    "READY".equalsIgnoreCase(status) || "COMPLETED".equalsIgnoreCase(status), null, null);
        }

        public PlayerAudioOption(
                Long id,
                String languageCode,
                String languageName,
                String trackName,
                String codec,
                String channels,
                boolean originalTrack,
                boolean defaultTrack,
                String status,
                boolean available,
                String audioPlaylistUrl) {
            this(id, languageCode, languageName, trackName, codec, channels, originalTrack, defaultTrack, status,
                    available, audioPlaylistUrl, null);
        }
    }

    public record AdminAudioTrackItem(
            Long id,
            String movieId,
            String languageCode,
            String languageName,
            String trackName,
            String codec,
            String channels,
            Integer durationSeconds,
            boolean isDefault,
            boolean originalTrack,
            String processingStatus,
            String errorMessage,
            String manifestReference,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record AdminAudioTracksStatusResponse(
            String movieId,
            String movieProcessingStatus,
            int totalTracks,
            int readyCount,
            int processingCount,
            int failedCount,
            List<String> availableLanguages,
            List<AdminAudioTrackItem> tracks) {
    }

    public record PlayerSubtitleOption(
            Long id,
            String languageCode,
            String languageName,
            String displayName,
            String subtitleFormat,
            boolean defaultTrack,
            String subtitleUrl) {
    }

    public record MovieAudioTrackItem(
            Long id,
            String languageCode,
            String languageName,
            String trackName,
            String codec,
            String channels,
            boolean isDefault,
            boolean originalTrack,
            boolean available,
            String processingStatus,
            String audioPlaylistUrl) {
    }

    public record MovieAudioTracksResponse(
            String movieId,
            String defaultLanguageCode,
            List<MovieAudioTrackItem> audioTracks) {
    }

    public record MovieSubtitleTrackItem(
            Long id,
            String languageCode,
            String languageName,
            String displayName,
            String subtitleFormat,
            boolean isDefault,
            boolean available,
            String subtitleUrl) {
    }

    public record MovieSubtitleTracksResponse(
            String movieId,
            List<MovieSubtitleTrackItem> subtitleTracks) {
    }

    public record UserPlaybackPreferenceRequest(
            String audioLanguage,
            String subtitleLanguage) {
    }

    public record UserPlaybackPreferenceResponse(
            String audioLanguage,
            String subtitleLanguage,
            Instant updatedAt) {
    }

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
            String selectedAudioCode,
            AudioTrackInfo audioInfo,
            List<String> availableAudioLanguages,
            List<PlayerAudioOption> audioTracks,
            String selectedSubtitles,
            SubtitleTrackInfo subtitleInfo,
            List<String> availableSubtitles,
            List<PlayerSubtitleOption> subtitleTracks,
            boolean accessGranted,
            boolean requiresPayment,
            String accessTier,
            Integer purchasePrice,
            Integer rentalPrice,
            Integer rentalHours,
            Integer durationSeconds,
            Integer introStartSeconds,
            Integer introEndSeconds,
            Integer recapStartSeconds,
            Integer recapEndSeconds,
            Integer creditsStartSeconds) {
    }

    public record RateMediaRequest(
            @Min(value = 1, message = "Rating must be between 1 and 5") @Max(value = 5, message = "Rating must be between 1 and 5") int rating) {
    }

    public record MediaRatingResponse(
            String mediaId,
            int rating) {
    }

    public record UpdatePreferencesRequest(
            Boolean autoplay,
            Boolean notifications,
            Boolean dataSaver) {
    }
}
