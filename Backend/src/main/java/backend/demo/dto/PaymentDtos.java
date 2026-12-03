package backend.demo.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public final class PaymentDtos {
    private PaymentDtos() {}

    public record PaymentConfigResponse(
        boolean configured,
        boolean webhookConfigured,
        String keyId,
        String mode,
        String currency,
        String brandName,
        int gracePeriodHours
    ) {}

    public record CreateOrderRequest(
        @NotBlank(message = "type is required")
        String type,
        String mediaId,
        String planId,
        String billingCycle,
        String idempotencyKey,
        String customerContact
    ) {}

    public record CreateSubscriptionCheckoutRequest(
        @NotBlank(message = "planId is required")
        String planId,
        String billingCycle,
        String idempotencyKey,
        String customerContact
    ) {
        public CreateSubscriptionCheckoutRequest(String planId, String billingCycle, String idempotencyKey) {
            this(planId, billingCycle, idempotencyKey, null);
        }
    }

    public record IssueRefundRequest(
        Long amountPaise,
        String reason,
        String idempotencyKey
    ) {}

    public record RefundRecordResponse(
        String id,
        String paymentTransactionId,
        String razorpayPaymentId,
        String razorpayRefundId,
        long amountPaise,
        String amountDisplay,
        String currency,
        String refundType,
        String status,
        String reason,
        String failureReason,
        String mode,
        Instant createdAt,
        Instant processedAt
    ) {}

    public record WebhookEventLogResponse(
        Long id,
        String eventId,
        String eventType,
        String razorpayPaymentId,
        String razorpayOrderId,
        String razorpaySubscriptionId,
        String status,
        String note,
        String processingError,
        String mode,
        Instant receivedAt,
        Instant processedAt
    ) {}

    public record ReconciliationSummaryResponse(
        int scannedTransactions,
        int capturedTransactions,
        int failedTransactions,
        int expiredTransactions,
        int reconciledRefunds,
        int expiredSubscriptions,
        Instant executedAt
    ) {}

    public record CheckoutSessionResponse(
        String transactionId,
        String flowType,
        String keyId,
        String mode,
        String currency,
        long amountPaise,
        String amountDisplay,
        String razorpayOrderId,
        String razorpaySubscriptionId,
        String planId,
        String planName,
        String billingCycle,
        String mediaId,
        String mediaTitle,
        String brandName,
        String description,
        String customerName,
        String customerEmail,
        String customerContact,
        String status
    ) {}

    public record VerifyPaymentRequest(
        @NotBlank(message = "transactionId is required")
        String transactionId,
        String razorpayOrderId,
        String razorpaySubscriptionId,
        @NotBlank(message = "razorpayPaymentId is required")
        String razorpayPaymentId,
        @NotBlank(message = "razorpaySignature is required")
        String razorpaySignature
    ) {}

    public record MarkPaymentFailedRequest(
        @NotBlank(message = "transactionId is required")
        String transactionId,
        String razorpayPaymentId,
        String reason
    ) {}

    public record MediaPurchaseResponse(
        Long id,
        String mediaId,
        String mediaTitle,
        String purchaseType,
        String amountDisplay,
        Instant purchasedAt,
        Instant expiresAt,
        boolean active
    ) {}

    public record PaymentVerificationResponse(
        String transactionId,
        String status,
        boolean verified,
        boolean entitlementActive,
        String message,
        String paymentMethod,
        String razorpayPaymentId,
        String razorpayOrderId,
        String razorpaySubscriptionId,
        SubscriptionDtos.ActiveSubscriptionResponse subscription,
        MediaPurchaseResponse purchase
    ) {}

    public record PaymentHistoryItemResponse(
        String id,
        String paymentType,
        String plan,
        String planId,
        String mediaId,
        String billingCycle,
        String amount,
        int amountValue,
        long amountPaise,
        long refundedAmountPaise,
        String currency,
        String paymentMethod,
        String date,
        String status,
        String razorpayOrderId,
        String razorpaySubscriptionId,
        String razorpayPaymentId,
        String failureReason,
        String refundId,
        String mode,
        Instant createdAt,
        Instant verifiedAt
    ) {}

    public record EntitlementCheckResponse(
        String mediaId,
        String accessTier,
        boolean entitled,
        String reason,
        boolean hasActiveSubscription,
        boolean hasValidPurchase,
        Integer purchasePrice,
        Integer rentalPrice,
        Integer rentalHours
    ) {}
}
