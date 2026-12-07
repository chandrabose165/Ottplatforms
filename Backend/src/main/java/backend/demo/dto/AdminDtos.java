package backend.demo.dto;

import backend.demo.dto.CatalogDtos.MediaResponse;
import backend.demo.dto.CatalogDtos.PlayerAudioOption;
import backend.demo.dto.CatalogDtos.PlayerQualityOption;
import backend.demo.dto.CatalogDtos.PlayerSubtitleOption;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class AdminDtos {
    private AdminDtos() {}

    public record CreateContentRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 100, message = "Title must be at most 100 characters")
        String title,

        String type,
        String genre,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        @Min(value = 1900, message = "Year must be >= 1900")
        @Max(value = 2100, message = "Year must be <= 2100")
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
        String image,
        Boolean published,
        String country,
        String ageRating,
        Boolean kidsFriendly,
        String contentCategory,
        String targetAgeGroup,
        String backdropUrl,
        String trailerUrl,
        String thumbnailUrl,
        String accessTier,
        Integer purchasePrice,
        Integer rentalPrice,
        Integer rentalHours,
        String publishAt,
        String availableUntil,
        Integer introStartSeconds,
        Integer introEndSeconds,
        Integer recapStartSeconds,
        Integer recapEndSeconds,
        Integer creditsStartSeconds,
        List<String> tags,
        Boolean featured,
        String imdb,
        String subtitle,
        String badge
    ) {}

    public record UpdateContentRequest(
        @Size(max = 100, message = "Title must be at most 100 characters")
        String title,
        String type,
        String genre,
        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,
        @Min(value = 1900, message = "Year must be >= 1900")
        @Max(value = 2100, message = "Year must be <= 2100")
        Integer year,
        String originalLanguage,
        List<String> languages,
        String rating,
        String duration,
        Integer seasons,
        Integer episodes,
        String seriesStatus,
        Boolean published,
        String country,
        String ageRating,
        Boolean kidsFriendly,
        String contentCategory,
        String targetAgeGroup,
        String image,
        String backdropUrl,
        String trailerUrl,
        String thumbnailUrl,
        List<String> tags,
        Boolean featured,
        String accessTier,
        Integer purchasePrice,
        Integer rentalPrice,
        Integer rentalHours,
        String publishAt,
        String availableUntil,
        Integer introStartSeconds,
        Integer introEndSeconds,
        Integer recapStartSeconds,
        Integer recapEndSeconds,
        Integer creditsStartSeconds,
        String imdb,
        String subtitle,
        String badge
    ) {}

    public record SeasonRequest(
        @Min(1) Integer seasonNumber,
        @NotBlank String title,
        String description,
        Integer releaseYear,
        Boolean published
    ) {}

    public record EpisodeUpdateRequest(
        Integer episodeNumber,
        String title,
        String description,
        String duration,
        String originalLanguage,
        Boolean published,
        Integer introStartSeconds,
        Integer introEndSeconds,
        Integer recapStartSeconds,
        Integer recapEndSeconds,
        Integer creditsStartSeconds
    ) {}

    public record LiveChannelRequest(
        @NotBlank String name,
        @NotBlank String category,
        String language,
        String viewers,
        String color,
        String logoUrl,
        String streamFormat,
        String streamUrl,
        Boolean live,
        Boolean published
    ) {}

    public record AdminLiveChannelResponse(
        Long id,
        String name,
        String category,
        String viewers,
        String color,
        boolean live,
        String language,
        String logoUrl,
        String streamFormat,
        String streamUrl,
        boolean published,
        List<CatalogDtos.LiveProgramResponse> programs
    ) {}

    public record LiveProgramRequest(
        @NotBlank String title,
        String description,
        String category,
        @NotBlank String startTime,
        @NotBlank String endTime,
        Boolean currentProgram
    ) {}

    public record SportsTournamentRequest(
        @NotBlank String name,
        @NotBlank String sport,
        String season,
        String country,
        String description,
        String logoUrl
    ) {}

    public record SportsTeamRequest(
        @NotBlank String name,
        @NotBlank String shortName,
        @NotBlank String sport,
        String country,
        String logoUrl
    ) {}

    public record SportsMatchRequest(
        @NotBlank String title,
        @NotBlank String sport,
        String league,
        String teams,
        String status,
        String scheduleTime,
        String viewers,
        String venue,
        String color,
        String tournamentId,
        String homeTeamId,
        String awayTeamId,
        String scoreSummary,
        String streamUrl,
        Boolean published
    ) {}

    public record AdminSportsMatchResponse(
        String id,
        String title,
        String sport,
        String league,
        String teams,
        String status,
        String scheduleTime,
        String viewers,
        String venue,
        String color,
        String tournamentId,
        String homeTeamId,
        String awayTeamId,
        String scoreSummary,
        String streamUrl,
        String highlightStatus,
        String highlightPlaylistUrl,
        String externalMatchId,
        String sourceProvider,
        boolean published
    ) {}

    public record GameRequest(
        @NotBlank String title,
        @NotBlank String category,
        @NotBlank String description,
        String players,
        String image,
        String accent,
        String launchUrl,
        Boolean available,
        String availabilityStatus,
        Boolean published
    ) {}

    public record MediaAssetsResponse(
        MediaResponse media,
        String originalLanguage,
        String originalFilename,
        Long sourceFileSize,
        Integer sourceWidth,
        Integer sourceHeight,
        String originalResolution,
        String videoCodec,
        String audioCodec,
        Long videoBitrate,
        String frameRate,
        Integer durationSeconds,
        String processingStatus,
        Integer processingProgress,
        String processingError,
        boolean hlsAvailable,
        String masterPlaylistUrl,
        Instant createdAt,
        Instant updatedAt,
        List<PlayerQualityOption> qualities,
        List<PlayerAudioOption> audioTracks,
        List<PlayerSubtitleOption> subtitleTracks,
        Integer introStartSeconds,
        Integer introEndSeconds,
        Integer recapStartSeconds,
        Integer recapEndSeconds,
        Integer creditsStartSeconds
    ) {}

    public record DashboardStat(
        String label,
        String value,
        String change
    ) {}

    public record ActivityItem(
        String icon,
        String label,
        String sub,
        String time,
        String color
    ) {}

    public record DashboardResponse(
        List<DashboardStat> stats,
        List<ActivityItem> recentActivity
    ) {}

    public record AnalyticsResponse(
        String range,
        String streams,
        String newUsers,
        String completion,
        List<Integer> bars,
        List<String> labels
    ) {}

    public record AdminPaymentResponse(
        String id,
        String customer,
        String plan,
        String amount,
        String date,
        String status,
        String paymentMethod,
        long amountPaise,
        long refundedAmountPaise,
        String razorpayPaymentId,
        String refundId,
        String mode
    ) {}

    public record PlatformSettingsResponse(
        boolean registrationsOpen,
        boolean maintenanceMode,
        boolean emailNotifications
    ) {}

    public record UpdatePlatformSettingsRequest(
        Boolean registrationsOpen,
        Boolean maintenanceMode,
        Boolean emailNotifications
    ) {}
}
