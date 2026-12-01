package backend.demo.dto;

import backend.demo.dto.CatalogDtos.MediaResponse;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class FeatureDtos {
    private FeatureDtos() {}

    public record ForgotPasswordRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email")
        String email
    ) {}

    public record ForgotPasswordResponse(
        String message,
        String email,
        String resetCode
    ) {}

    public record ResetPasswordRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email")
        String email,

        @NotBlank(message = "Reset code is required")
        String resetCode,

        @NotBlank(message = "New password is required")
        @Size(min = 6, message = "At least 6 characters")
        String newPassword
    ) {}

    public record OAuthLoginRequest(
        @NotBlank(message = "Provider is required")
        String provider,
        String email,
        String name
    ) {}

    public record NotificationResponse(
        Long id,
        String title,
        String message,
        String type,
        boolean read,
        Instant createdAt
    ) {}

    public record NotificationsSummaryResponse(
        long unreadCount,
        List<NotificationResponse> items
    ) {}

    public record WatchHistoryItemResponse(
        MediaResponse media,
        int watchCount,
        int progress,
        int elapsedSeconds,
        Instant lastWatchedAt
    ) {}

    public record DownloadRequest(
        String quality
    ) {}

    public record DownloadItemResponse(
        Long id,
        String mediaId,
        MediaResponse media,
        String quality,
        String status,
        String sizeLabel,
        Instant createdAt
    ) {}

    public record ParentalControlResponse(
        boolean pinEnabled,
        String maxAgeRating,
        boolean kidsModeLocked,
        List<String> restrictedGenres
    ) {}

    public record UpdateParentalControlRequest(
        Boolean pinEnabled,
        String pinCode,
        String currentPin,
        String maxAgeRating,
        Boolean kidsModeLocked,
        List<String> restrictedGenres
    ) {}

    public record VerifyPinRequest(
        @NotBlank(message = "PIN is required")
        String pin
    ) {}

    public record SupportTicketRequest(
        String name,
        String email,
        String category,
        @NotBlank(message = "Subject is required")
        String subject,
        @NotBlank(message = "Message is required")
        String message
    ) {}

    public record SupportTicketResponse(
        Long id,
        String name,
        String email,
        String category,
        String subject,
        String message,
        String status,
        Instant createdAt
    ) {}

    public record SupportPageResponse(
        String slug,
        String title,
        String summary,
        List<String> sections
    ) {}

    public record FaqItemResponse(
        String id,
        String question,
        String answer
    ) {}

    public record CastMemberResponse(
        String name,
        String role,
        String initial
    ) {}

    public record TrailerResponse(
        String id,
        String title,
        String duration,
        String type,
        String thumbnail,
        String trailerUrl
    ) {}

    public record MediaDetailsResponse(
        MediaResponse media,
        List<CastMemberResponse> cast,
        List<TrailerResponse> trailers,
        List<MediaResponse> similar,
        int userRating,
        boolean downloaded,
        boolean isFavorite
    ) {}

    public record SportsEventResponse(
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
        boolean highlightAvailable,
        String highlightStatus,
        String highlightPlaylistUrl,
        boolean hasLiveStream,
        String externalMatchId,
        String sourceProvider,
        boolean published
    ) {}

    public record LiveChannelWatchResponse(
        Long id,
        String name,
        String category,
        String viewers,
        String color,
        boolean live,
        String status,
        String streamQuality,
        String language,
        String logoUrl,
        String streamFormat,
        String streamUrl,
        CatalogDtos.LiveProgramResponse currentProgram,
        List<CatalogDtos.LiveProgramResponse> upcomingPrograms
    ) {}

    public record GameLaunchResponse(
        String id,
        String title,
        String category,
        String players,
        String status,
        String sessionId,
        String launchUrl,
        boolean available,
        String availabilityStatus
    ) {}
}
