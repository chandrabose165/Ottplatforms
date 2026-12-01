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

        @Size(max = 500, message = "Description must be at most 500 characters")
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
        Boolean published
    ) {}

    public record UpdateContentRequest(
        @Size(max = 100, message = "Title must be at most 100 characters")
        String title,
        String genre,
        @Size(max = 500, message = "Description must be at most 500 characters")
        String description,
        @Min(value = 1900, message = "Year must be >= 1900")
        @Max(value = 2100, message = "Year must be <= 2100")
        Integer year,
        String originalLanguage,
        String rating,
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
        List<PlayerSubtitleOption> subtitleTracks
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
        String paymentMethod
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
