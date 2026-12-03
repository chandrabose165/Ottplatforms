package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.PaymentDtos.CheckoutSessionResponse;
import backend.demo.dto.PaymentDtos.CreateSubscriptionCheckoutRequest;
import backend.demo.dto.SubscriptionDtos.*;
import backend.demo.exception.ApiException;
import backend.demo.service.PaymentService;
import backend.demo.service.UserActivityService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class SubscriptionController {

    private final UserActivityService activityService;
    private final PaymentService paymentService;

    public SubscriptionController(UserActivityService activityService, PaymentService paymentService) {
        this.activityService = activityService;
        this.paymentService = paymentService;
    }

    @GetMapping("/plans")
    public ResponseEntity<List<PlanResponse>> getPlans() {
        return ResponseEntity.ok(activityService.getPlans());
    }

    @GetMapping("/subscriptions/current")
    public ResponseEntity<ActiveSubscriptionResponse> getCurrentSubscription() {
        ActiveSubscriptionResponse active = paymentService.getCurrentSubscription(SecurityUtils.requireUserId());
        if (active == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(active);
    }

    @GetMapping("/subscriptions/manage")
    public ResponseEntity<SubscriptionManagementResponse> getSubscriptionManagement() {
        return ResponseEntity.ok(paymentService.getSubscriptionManagement(SecurityUtils.requireUserId()));
    }

    @PostMapping("/subscriptions/cancel")
    public ResponseEntity<ActiveSubscriptionResponse> cancelSubscription(
            @RequestBody(required = false) CancelSubscriptionRequest request) {
        boolean atPeriodEnd = request == null || request.cancelAtPeriodEnd() == null || request.cancelAtPeriodEnd();
        return ResponseEntity.ok(paymentService.cancelSubscription(SecurityUtils.requireUserId(), atPeriodEnd));
    }

    @PostMapping("/subscriptions/change-plan")
    public ResponseEntity<CheckoutSessionResponse> changePlan(
            @Valid @RequestBody ChangePlanRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.ok(paymentService.changePlan(SecurityUtils.requireUserId(), request, idempotencyKey));
    }

    @PostMapping("/subscriptions/activate")
    public ResponseEntity<ActiveSubscriptionResponse> activateSubscription(
            @Valid @RequestBody ActivateSubscriptionRequest request) {
        throw new ApiException(
                HttpStatus.PAYMENT_REQUIRED,
                "Direct subscription activation is disabled. Complete Razorpay checkout via /api/payments/subscriptions and /api/payments/verify.");
    }
}
