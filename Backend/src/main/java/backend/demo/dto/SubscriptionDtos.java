package backend.demo.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;

public final class SubscriptionDtos {
    private SubscriptionDtos() {}

    public record PlanResponse(
        String id,
        String name,
        String price,
        int priceAmount,
        Integer quarterlyPriceAmount,
        Integer yearlyPriceAmount,
        String period,
        String quality,
        String maxVideoQuality,
        String devices,
        int maxScreens,
        boolean adsFree,
        boolean downloadsAllowed,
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
        boolean active,
        String status,
        String billingCycle,
        boolean autoRenew,
        boolean cancelAtPeriodEnd,
        Instant nextBillingAt,
        Instant gracePeriodEndsAt,
        Instant cancelledAt,
        String razorpaySubscriptionId,
        String mode
    ) {}

    public record SubscriptionHistoryResponse(
        Long id,
        String planId,
        String planName,
        String billingCycle,
        String amount,
        String status,
        String razorpaySubscriptionId,
        Instant periodStart,
        Instant periodEnd,
        String note,
        Instant createdAt
    ) {}

    public record SubscriptionManagementResponse(
        ActiveSubscriptionResponse current,
        boolean entitled,
        boolean gracePeriodActive,
        List<SubscriptionHistoryResponse> history
    ) {}

    public record CancelSubscriptionRequest(
        Boolean cancelAtPeriodEnd
    ) {}

    public record ChangePlanRequest(
        @NotBlank(message = "planId is required")
        String planId,
        String billingCycle,
        String timing,
        String idempotencyKey,
        String customerContact
    ) {}
}
