package backend.demo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "At least 6 characters")
        String password,

        Boolean remember
    ) {}

    public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        String name,

        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "At least 6 characters")
        String password,

        String confirm,
        Boolean agreed
    ) {}

    public record UserResponse(
        Long id,
        String name,
        String email,
        String plan,
        String membership,
        String status,
        String role,
        String phone
    ) {}

    public record ProfileResponse(
        String id,
        String label,
        String description,
        String icon,
        String avatar,
        String accent,
        boolean defaultProfile
    ) {}

    public record PreferencesResponse(
        boolean autoplay,
        boolean notifications,
        boolean dataSaver
    ) {}

    public record AuthResponse(
        String token,
        UserResponse user,
        List<ProfileResponse> profiles,
        PreferencesResponse preferences,
        SubscriptionDtos.ActiveSubscriptionResponse subscription,
        List<String> favorites,
        Map<String, Map<String, Integer>> watchCounts
    ) {}
}
