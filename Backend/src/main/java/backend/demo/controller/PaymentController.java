package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.PaymentDtos.*;
import backend.demo.service.PaymentService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/payments/config")
    public ResponseEntity<PaymentConfigResponse> getConfig() {
        return ResponseEntity.ok(paymentService.getPublicConfig());
    }

    @PostMapping("/payments/orders")
    public ResponseEntity<CheckoutSessionResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.ok(paymentService.createOrder(SecurityUtils.requireUserId(), request, idempotencyKey));
    }

    @PostMapping("/payments/subscriptions")
    public ResponseEntity<CheckoutSessionResponse> createSubscriptionCheckout(
            @Valid @RequestBody CreateSubscriptionCheckoutRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.ok(paymentService.createSubscriptionCheckout(
                SecurityUtils.requireUserId(), request, idempotencyKey));
    }

    @PostMapping("/payments/verify")
    public ResponseEntity<PaymentVerificationResponse> verifyPayment(
            @Valid @RequestBody VerifyPaymentRequest request) {
        return ResponseEntity.ok(paymentService.verifyPayment(SecurityUtils.requireUserId(), request));
    }

    @PostMapping("/payments/fail")
    public ResponseEntity<PaymentHistoryItemResponse> markPaymentFailed(
            @Valid @RequestBody MarkPaymentFailedRequest request) {
        return ResponseEntity.ok(paymentService.markPaymentFailed(SecurityUtils.requireUserId(), request));
    }

    @GetMapping("/payments/{transactionId}/status")
    public ResponseEntity<PaymentVerificationResponse> getTransactionStatus(@PathVariable String transactionId) {
        return ResponseEntity.ok(paymentService.getTransactionStatus(SecurityUtils.requireUserId(), transactionId));
    }

    @GetMapping("/payments/{transactionId}/refunds")
    public ResponseEntity<List<RefundRecordResponse>> getTransactionRefunds(@PathVariable String transactionId) {
        return ResponseEntity.ok(paymentService.getRefundsForTransaction(
                SecurityUtils.requireUserId(), SecurityUtils.isAdmin(), transactionId));
    }

    @GetMapping("/payments/history")
    public ResponseEntity<List<PaymentHistoryItemResponse>> getPaymentHistory() {
        return ResponseEntity.ok(paymentService.getPaymentHistory(SecurityUtils.requireUserId()));
    }

    @GetMapping("/payments/purchases")
    public ResponseEntity<List<MediaPurchaseResponse>> getUserPurchases() {
        return ResponseEntity.ok(paymentService.getUserPurchases(SecurityUtils.requireUserId()));
    }

    @GetMapping("/payments/entitlements/{mediaId}")
    public ResponseEntity<EntitlementCheckResponse> checkEntitlement(@PathVariable String mediaId) {
        return ResponseEntity.ok(paymentService.checkMediaEntitlement(SecurityUtils.optionalUserId(), mediaId));
    }

    @PostMapping("/webhooks/razorpay")
    public ResponseEntity<Map<String, Object>> handleRazorpayWebhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId) {
        return ResponseEntity.ok(paymentService.handleWebhook(rawBody, signature, eventId));
    }
}
