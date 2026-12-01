package backend.demo.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public final class SubscriptionDtos {
    private SubscriptionDtos() {}

    public record PlanResponse(
        String id,
        String name,
        String price,
        int priceAmount,
        String period,
        String quality,
        String devices,
        List<String> features,
        String color,
        boolean highlight,
        String badge
    ) {}

    public record ActivateSubscriptionRequest(
        @NotBlank(message = "planId is required")
        String planId,
        String paymentMethod
    ) {}

    public record ActiveSubscriptionResponse(
        String id,
        String name,
        String price,
        String period,
        String quality,
        String devices,
        List<String> features,
        String color,
        boolean highlight,
        String badge,
        String paymentMethod,
        Long expiresAt,
        boolean active
    ) {}
}
