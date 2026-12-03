package backend.demo.service;

import backend.demo.config.RazorpayProperties;
import backend.demo.dto.DtoMapper;
import backend.demo.dto.PaymentDtos.*;
import backend.demo.dto.SubscriptionDtos.*;
import backend.demo.entity.*;
import backend.demo.exception.ApiException;
import backend.demo.repository.*;
import backend.demo.service.RazorpayGatewayClient.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private static final DateTimeFormatter TX_DATE_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.ENGLISH);

    public static final String STATUS_CREATED = "CREATED";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_AUTHORIZED = "AUTHORIZED";
    public static final String STATUS_CAPTURED = "CAPTURED";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_PARTIALLY_REFUNDED = "PARTIALLY_REFUNDED";
    public static final String STATUS_REFUNDED = "REFUNDED";

    private final RazorpayProperties properties;
    private final RazorpayGatewayClient gatewayClient;
    private final RazorpaySignatureService signatureService;
    private final SubscriptionPlanRepository planRepo;
    private final UserSubscriptionRepository subscriptionRepo;
    private final SubscriptionHistoryRepository subHistoryRepo;
    private final PaymentTransactionRepository paymentRepo;
    private final RefundRecordRepository refundRepo;
    private final MediaPurchaseRepository purchaseRepo;
    private final RazorpayPlanMappingRepository planMappingRepo;
    private final RazorpayWebhookEventRepository webhookRepo;
    private final UserAccountRepository userRepo;
    private final MediaItemRepository mediaRepo;
    private final ActivityLogRepository activityRepo;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate requiresNewTx;
    private final java.util.concurrent.ConcurrentHashMap<String, Object> planCreationLocks = new java.util.concurrent.ConcurrentHashMap<>();

    public PaymentService(
            RazorpayProperties properties,
            RazorpayGatewayClient gatewayClient,
            RazorpaySignatureService signatureService,
            SubscriptionPlanRepository planRepo,
            UserSubscriptionRepository subscriptionRepo,
            SubscriptionHistoryRepository subHistoryRepo,
            PaymentTransactionRepository paymentRepo,
            RefundRecordRepository refundRepo,
            MediaPurchaseRepository purchaseRepo,
            RazorpayPlanMappingRepository planMappingRepo,
            RazorpayWebhookEventRepository webhookRepo,
            UserAccountRepository userRepo,
            MediaItemRepository mediaRepo,
            ActivityLogRepository activityRepo,
            ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager) {
        this.properties = properties;
        this.gatewayClient = gatewayClient;
        this.signatureService = signatureService;
        this.planRepo = planRepo;
        this.subscriptionRepo = subscriptionRepo;
        this.subHistoryRepo = subHistoryRepo;
        this.paymentRepo = paymentRepo;
        this.refundRepo = refundRepo;
        this.purchaseRepo = purchaseRepo;
        this.planMappingRepo = planMappingRepo;
        this.webhookRepo = webhookRepo;
        this.userRepo = userRepo;
        this.mediaRepo = mediaRepo;
        this.activityRepo = activityRepo;
        this.objectMapper = objectMapper;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public PaymentConfigResponse getPublicConfig() {
        return new PaymentConfigResponse(
                properties.isConfigured(),
                properties.isWebhookConfigured(),
                properties.isConfigured() ? properties.getKeyId() : "",
                properties.resolveMode(),
                properties.getCurrency(),
                properties.getBrandName(),
                properties.getGracePeriodHours()
        );
    }

    @Transactional
    public CheckoutSessionResponse createOrder(Long userId, CreateOrderRequest request) {
        return createOrder(userId, request, null);
    }

    @Transactional
    public CheckoutSessionResponse createOrder(Long userId, CreateOrderRequest request, String headerIdempotencyKey) {
        ensureGatewayReady();
        UserAccount user = requireUser(userId);
        applyCustomerContactIfPresent(user, request.customerContact());
        String type = normalizeOrderType(request.type());
        String idempKey = normalizeIdempotencyKey(firstNonBlank(headerIdempotencyKey, request.idempotencyKey()));

        if ("SUBSCRIPTION_ONE_TIME".equals(type)) {
            SubscriptionPlan plan = requirePlan(request.planId());
            String cycle = normalizeCycle(request.billingCycle());
            int amountInr = resolvePlanPriceInr(plan, cycle);
            long amountPaise = amountInr * 100L;

            if (idempKey != null) {
                Optional<PaymentTransaction> existing = paymentRepo.findByUserIdAndIdempotencyKey(userId, idempKey);
                if (existing.isPresent()) {
                    return reuseIdempotentOrder(existing.get(), user, "SUBSCRIPTION", plan.getId(), null, cycle,
                            plan.getName(), null, plan.getName() + " · " + cycleLabel(cycle));
                }
            }

            String txId = newTransactionId();
            RazorpayOrderData order = gatewayClient.createOrder(
                    amountPaise,
                    properties.getCurrency(),
                    txId,
                    Map.of(
                            "userId", String.valueOf(userId),
                            "planId", plan.getId(),
                            "billingCycle", cycle,
                            "paymentType", "SUBSCRIPTION",
                            "transactionId", txId,
                            "mode", properties.resolveMode()
                    ));
            PaymentTransaction tx = buildTransaction(
                    txId, user, "SUBSCRIPTION", cycle, plan.getId(), null,
                    plan.getName() + " (" + cycleLabel(cycle) + ")",
                    amountInr, amountPaise);
            tx.setRazorpayOrderId(order.id());
            tx.setIdempotencyKey(idempKey);
            try {
                paymentRepo.saveAndFlush(tx);
            } catch (DataIntegrityViolationException dup) {
                if (idempKey != null) {
                    PaymentTransaction winner = requiresNewTx.execute(
                            s -> paymentRepo.findByUserIdAndIdempotencyKey(userId, idempKey).orElse(null));
                    if (winner != null) {
                        return toCheckoutSessionResponse(winner, user, plan.getName(), null,
                                plan.getName() + " · " + cycleLabel(cycle), "ORDER");
                    }
                }
                throw dup;
            }

            return toCheckoutSessionResponse(tx, user, plan.getName(), null,
                    plan.getName() + " · " + cycleLabel(cycle), "ORDER");
        }

        if (request.mediaId() == null || request.mediaId().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "mediaId is required for movie purchase or rental");
        }
        MediaItem media = mediaRepo.findById(request.mediaId().trim())
                .filter(MediaItem::isAvailableToUsers)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media title not found"));

        boolean isRent = "MOVIE_RENTAL".equals(type);
        Integer priceInr = isRent ? media.getRentalPrice() : media.getPurchasePrice();
        if (priceInr == null || priceInr <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    isRent ? "Rental is not enabled for this title" : "Purchase is not enabled for this title");
        }

        if (idempKey != null) {
            Optional<PaymentTransaction> existing = paymentRepo.findByUserIdAndIdempotencyKey(userId, idempKey);
            if (existing.isPresent()) {
                return reuseIdempotentOrder(existing.get(), user, type, null, media.getId(), "ONE_TIME",
                        null, media.getTitle(), media.getTitle() + (isRent ? " · Rental" : " · Purchase"));
            }
        }

        Instant now = Instant.now();
        boolean alreadyOwned = purchaseRepo.findByUserIdAndMediaIdOrderByPurchasedAtDesc(userId, media.getId()).stream()
                .anyMatch(p -> p.isCurrentlyEntitled(now));
        if (alreadyOwned) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have active access to this title");
        }

        long amountPaise = priceInr * 100L;
        String txId = newTransactionId();
        RazorpayOrderData order = gatewayClient.createOrder(
                amountPaise,
                properties.getCurrency(),
                txId,
                Map.of(
                        "userId", String.valueOf(userId),
                        "mediaId", media.getId(),
                        "paymentType", type,
                        "transactionId", txId,
                        "mode", properties.resolveMode()
                ));

        PaymentTransaction tx = buildTransaction(
                txId, user, type, "ONE_TIME", null, media.getId(),
                media.getTitle() + (isRent ? " (Rent)" : " (Buy)"),
                priceInr, amountPaise);
        tx.setRazorpayOrderId(order.id());
        tx.setIdempotencyKey(idempKey);
        try {
            paymentRepo.saveAndFlush(tx);
        } catch (DataIntegrityViolationException dup) {
            if (idempKey != null) {
                PaymentTransaction winner = requiresNewTx.execute(
                        s -> paymentRepo.findByUserIdAndIdempotencyKey(userId, idempKey).orElse(null));
                if (winner != null) {
                    return toCheckoutSessionResponse(winner, user, null, media.getTitle(),
                            media.getTitle() + (isRent ? " · Rental" : " · Purchase"), "ORDER");
                }
            }
            throw dup;
        }

        return toCheckoutSessionResponse(tx, user, null, media.getTitle(),
                media.getTitle() + (isRent ? " · Rental" : " · Purchase"), "ORDER");
    }

    @Transactional
    public CheckoutSessionResponse createSubscriptionCheckout(Long userId, CreateSubscriptionCheckoutRequest request) {
        return createSubscriptionCheckout(userId, request, null);
    }

    @Transactional
    public CheckoutSessionResponse createSubscriptionCheckout(
            Long userId, CreateSubscriptionCheckoutRequest request, String headerIdempotencyKey) {
        ensureGatewayReady();
        UserAccount user = requireUser(userId);
        applyCustomerContactIfPresent(user, request.customerContact());
        SubscriptionPlan plan = requirePlan(request.planId());
        String cycle = normalizeCycle(request.billingCycle());
        int amountInr = resolvePlanPriceInr(plan, cycle);
        long amountPaise = amountInr * 100L;
        String idempKey = normalizeIdempotencyKey(firstNonBlank(headerIdempotencyKey, request.idempotencyKey()));

        if (idempKey != null) {
            Optional<PaymentTransaction> existing = paymentRepo.findByUserIdAndIdempotencyKey(userId, idempKey);
            if (existing.isPresent()) {
                return reuseIdempotentOrder(existing.get(), user, "SUBSCRIPTION", plan.getId(), null, cycle,
                        plan.getName(), null, plan.getName() + " · " + cycleLabel(cycle) + " Subscription");
            }
        }

        String rzpPlanId = getOrCreateRazorpayPlan(plan, cycle, amountPaise);
        String txId = newTransactionId();
        RazorpaySubscriptionData rzpSub = gatewayClient.createSubscription(
                rzpPlanId,
                defaultTotalCountForCycle(cycle),
                Map.of(
                        "userId", String.valueOf(userId),
                        "planId", plan.getId(),
                        "billingCycle", cycle,
                        "transactionId", txId,
                        "mode", properties.resolveMode()
                ));

        PaymentTransaction tx = buildTransaction(
                txId, user, "SUBSCRIPTION", cycle, plan.getId(), null,
                plan.getName(), amountInr, amountPaise);
        tx.setRazorpaySubscriptionId(rzpSub.id());
        tx.setIdempotencyKey(idempKey);
        try {
            paymentRepo.saveAndFlush(tx);
        } catch (DataIntegrityViolationException dup) {
            if (idempKey != null) {
                PaymentTransaction winner = requiresNewTx.execute(
                        s -> paymentRepo.findByUserIdAndIdempotencyKey(userId, idempKey).orElse(null));
                if (winner != null) {
                    return toCheckoutSessionResponse(winner, user, plan.getName(), null,
                            plan.getName() + " · " + cycleLabel(cycle) + " Subscription", "SUBSCRIPTION");
                }
            }
            throw dup;
        }

        UserSubscription existingSub = subscriptionRepo.findByUserId(userId).orElse(null);
        Instant now = Instant.now();
        if (existingSub == null || !existingSub.isCurrentlyEntitled(now)) {
            UserSubscription pendingSub = existingSub != null ? existingSub : new UserSubscription();
            pendingSub.setUserId(userId);
            pendingSub.setPlanId(plan.getId());
            pendingSub.setPlanName(plan.getName());
            pendingSub.setPrice("₹" + amountInr);
            pendingSub.setPeriod(cyclePeriodSuffix(cycle));
            pendingSub.setQuality(plan.getQuality());
            pendingSub.setDevices(plan.getDevices());
            pendingSub.setPaymentMethod("Razorpay");
            pendingSub.setExpiresAt(0L);
            pendingSub.setActive(false);
            pendingSub.setStatus(STATUS_PENDING);
            pendingSub.setBillingCycle(cycle);
            pendingSub.setAutoRenew(true);
            pendingSub.setCancelAtPeriodEnd(false);
            pendingSub.setRazorpaySubscriptionId(rzpSub.id());
            pendingSub.setRazorpayPlanId(rzpPlanId);
            pendingSub.setRazorpayMode(properties.resolveMode());
            pendingSub.setLatestTransactionId(txId);
            pendingSub.setUpdatedAt(now);
            subscriptionRepo.save(pendingSub);
        } else {
            existingSub.setPendingPlanId(plan.getId());
            existingSub.setPendingBillingCycle(cycle);
            existingSub.setUpdatedAt(now);
            subscriptionRepo.save(existingSub);
        }

        recordSubscriptionHistory(userId, plan.getId(), plan.getName(), cycle, "₹" + amountInr,
                STATUS_CREATED, rzpSub.id(), null, null, "Checkout initiated");

        return toCheckoutSessionResponse(tx, user, plan.getName(), null,
                plan.getName() + " · " + cycleLabel(cycle) + " Subscription", "SUBSCRIPTION");
    }

    @Transactional
    public CheckoutSessionResponse changePlan(
            Long userId, ChangePlanRequest request, String headerIdempotencyKey) {
        String timing = request.timing() != null ? request.timing().trim().toUpperCase(Locale.ROOT) : "IMMEDIATE";
        if ("CYCLE_END".equals(timing)) {
            ensureGatewayReady();
            UserAccount user = requireUser(userId);
            SubscriptionPlan plan = requirePlan(request.planId());
            String cycle = normalizeCycle(request.billingCycle());
            int amountInr = resolvePlanPriceInr(plan, cycle);
            long amountPaise = amountInr * 100L;

            UserSubscription sub = subscriptionRepo.findByUserId(userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No active subscription found"));
            Instant now = Instant.now();
            if (!sub.isCurrentlyEntitled(now)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Active subscription required to schedule cycle-end change");
            }
            if (sub.getRazorpaySubscriptionId() == null || sub.getRazorpaySubscriptionId().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Cycle-end change requires an auto-renewing Razorpay subscription");
            }
            String rzpPlanId = getOrCreateRazorpayPlan(plan, cycle, amountPaise);
            RazorpaySubscriptionData updatedSub = gatewayClient.updateSubscription(
                    sub.getRazorpaySubscriptionId(), rzpPlanId, true);

            sub.setPendingPlanId(plan.getId());
            sub.setPendingBillingCycle(cycle);
            if (updatedSub != null && updatedSub.chargeAtEpochSeconds() != null) {
                sub.setNextBillingAt(Instant.ofEpochSecond(updatedSub.chargeAtEpochSeconds()));
            }
            sub.setUpdatedAt(now);
            subscriptionRepo.save(sub);

            recordSubscriptionHistory(userId, plan.getId(), plan.getName(), cycle, "₹" + amountInr,
                    "CHANGE_SCHEDULED", sub.getRazorpaySubscriptionId(), sub.getCurrentPeriodStart(),
                    sub.getCurrentPeriodEnd(), "Scheduled plan change at end of current billing period");

            return new CheckoutSessionResponse(
                    sub.getLatestTransactionId(), "SCHEDULED", properties.getKeyId(), properties.resolveMode(),
                    properties.getCurrency(), amountPaise, "₹" + amountInr,
                    null, sub.getRazorpaySubscriptionId(), plan.getId(), plan.getName(), cycle,
                    null, null, properties.getBrandName(),
                    "Scheduled switch to " + plan.getName() + " at next renewal",
                    user.getName(), user.getEmail(), user.getPhone(), "CHANGE_SCHEDULED"
            );
        }

        return createSubscriptionCheckout(
                userId,
                new CreateSubscriptionCheckoutRequest(
                        request.planId(), request.billingCycle(), request.idempotencyKey(), request.customerContact()),
                headerIdempotencyKey);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public PaymentVerificationResponse verifyPayment(Long userId, VerifyPaymentRequest request) {
        ensureGatewayReady();
        PaymentTransaction tx = paymentRepo.findByIdForUpdate(request.transactionId().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
        if (!Objects.equals(tx.getUserId(), userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied to this payment transaction");
        }
        String activeMode = properties.resolveMode();
        if (tx.getRazorpayMode() != null && !tx.getRazorpayMode().isBlank() && !tx.getRazorpayMode().equalsIgnoreCase(activeMode)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Payment was initiated in " + tx.getRazorpayMode() + " mode and cannot be verified in " + activeMode + " mode");
        }

        String paymentId = request.razorpayPaymentId().trim();
        String signature = request.razorpaySignature().trim();

        // Idempotent replay of already settled transaction with same payment id
        if ((STATUS_CAPTURED.equalsIgnoreCase(tx.getStatus())
                || STATUS_PARTIALLY_REFUNDED.equalsIgnoreCase(tx.getStatus())
                || STATUS_REFUNDED.equalsIgnoreCase(tx.getStatus()))
                && paymentId.equals(tx.getRazorpayPaymentId())) {
            return buildVerificationResponse(tx, STATUS_CAPTURED.equalsIgnoreCase(tx.getStatus()), "Payment already verified");
        }
        if ((STATUS_CAPTURED.equalsIgnoreCase(tx.getStatus())
                || STATUS_PARTIALLY_REFUNDED.equalsIgnoreCase(tx.getStatus())
                || STATUS_REFUNDED.equalsIgnoreCase(tx.getStatus()))
                && tx.getRazorpayPaymentId() != null
                && !tx.getRazorpayPaymentId().equals(paymentId)) {
            throw new ApiException(HttpStatus.CONFLICT, "Transaction is already settled with another payment");
        }

        boolean isSubscriptionFlow = tx.getRazorpaySubscriptionId() != null
                && (tx.getRazorpayOrderId() == null || tx.getRazorpayOrderId().isBlank());

        boolean sigValid;
        if (isSubscriptionFlow) {
            String subId = request.razorpaySubscriptionId() != null && !request.razorpaySubscriptionId().isBlank()
                    ? request.razorpaySubscriptionId().trim()
                    : tx.getRazorpaySubscriptionId();
            if (!Objects.equals(subId, tx.getRazorpaySubscriptionId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Subscription ID mismatch");
            }
            sigValid = signatureService.verifySubscriptionPaymentSignature(paymentId, subId, signature);
        } else {
            String orderId = request.razorpayOrderId() != null && !request.razorpayOrderId().isBlank()
                    ? request.razorpayOrderId().trim()
                    : tx.getRazorpayOrderId();
            if (!Objects.equals(orderId, tx.getRazorpayOrderId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Order ID mismatch");
            }
            sigValid = signatureService.verifyOrderPaymentSignature(orderId, paymentId, signature);
        }

        if (!sigValid) {
            tx.setStatus(STATUS_FAILED);
            tx.setFailureReason("Invalid Razorpay payment signature");
            tx.setUpdatedAt(Instant.now());
            paymentRepo.save(tx);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid payment signature");
        }

        // Prevent same Razorpay payment ID being reused across two different transactions
        Optional<PaymentTransaction> existingByRzpPay = paymentRepo.findByRazorpayPaymentId(paymentId);
        if (existingByRzpPay.isPresent() && !existingByRzpPay.get().getId().equals(tx.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "Duplicate Razorpay payment ID");
        }

        RazorpayPaymentData remotePayment = gatewayClient.fetchPayment(paymentId);
        validateRemotePaymentAgainstTransaction(tx, remotePayment, paymentId);

        tx.setRazorpayPaymentId(paymentId);
        tx.setRazorpaySignature(signature);
        if (remotePayment.invoiceId() != null && !remotePayment.invoiceId().isBlank()) {
            tx.setRazorpayInvoiceId(remotePayment.invoiceId());
        }
        if (remotePayment.method() != null && !remotePayment.method().isBlank()) {
            tx.setPaymentMethod(formatMethod(remotePayment.method()));
        }
        tx.setFailureReason(null);
        tx.setUpdatedAt(Instant.now());

        String mappedStatus = mapRazorpayPaymentStatus(remotePayment);
        tx.setStatus(mappedStatus);

        if (STATUS_FAILED.equals(mappedStatus)) {
            tx.setFailureReason(remotePayment.errorDescription() != null
                    ? remotePayment.errorDescription()
                    : "Payment failed at Razorpay");
            paymentRepo.save(tx);
            return buildVerificationResponse(tx, false, tx.getFailureReason());
        }

        if (STATUS_CAPTURED.equals(mappedStatus)) {
            tx.setVerifiedAt(Instant.now());
            paymentRepo.save(tx);
            fulfillTransaction(tx, null);
            return buildVerificationResponse(tx, true, "Payment verified and entitlement activated");
        }

        paymentRepo.save(tx);
        String msg = STATUS_AUTHORIZED.equals(mappedStatus)
                ? "Payment authorized and awaiting capture confirmation"
                : "Payment is pending confirmation from your bank/UPI app";
        return buildVerificationResponse(tx, false, msg);
    }

    @Transactional
    public PaymentHistoryItemResponse markPaymentFailed(Long userId, MarkPaymentFailedRequest request) {
        PaymentTransaction tx = paymentRepo.findByIdForUpdate(request.transactionId().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
        if (!Objects.equals(tx.getUserId(), userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied");
        }
        if (!isSettledStatus(tx.getStatus())) {
            tx.setStatus(STATUS_FAILED);
            if (request.razorpayPaymentId() != null && !request.razorpayPaymentId().isBlank()) {
                tx.setRazorpayPaymentId(request.razorpayPaymentId().trim());
            }
            tx.setFailureReason(request.reason() != null && !request.reason().isBlank()
                    ? request.reason().trim()
                    : "Payment failed or cancelled at checkout");
            tx.setUpdatedAt(Instant.now());
            tx = paymentRepo.save(tx);
        }
        return toPaymentHistoryItem(tx);
    }

    @Transactional
    public PaymentVerificationResponse getTransactionStatus(Long userId, String transactionId) {
        PaymentTransaction tx = paymentRepo.findById(transactionId.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
        if (!Objects.equals(tx.getUserId(), userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied to this payment transaction");
        }

        if (properties.isConfigured() && isReconcilableStatus(tx.getStatus())) {
            try {
                tx = reconcileSingleTransaction(tx.getId(), false);
            } catch (Exception ex) {
                log.debug("Transient status poll failure for tx {}: {}", tx.getId(), ex.getMessage());
            }
        }
        boolean verified = STATUS_CAPTURED.equalsIgnoreCase(tx.getStatus());
        return buildVerificationResponse(tx, verified, "Transaction status: " + tx.getStatus());
    }

    @Transactional
    public PaymentTransaction reconcileSingleTransaction(String transactionId, boolean expireStale) {
        PaymentTransaction tx = paymentRepo.findByIdForUpdate(transactionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
        if (!isReconcilableStatus(tx.getStatus()) || !properties.isConfigured()) {
            return tx;
        }
        if (tx.getRazorpayMode() != null && !tx.getRazorpayMode().isBlank()
                && !tx.getRazorpayMode().equalsIgnoreCase(properties.resolveMode())) {
            return tx;
        }

        Instant now = Instant.now();
        if (tx.getRazorpayPaymentId() != null && !tx.getRazorpayPaymentId().isBlank()) {
            RazorpayPaymentData remote = gatewayClient.fetchPayment(tx.getRazorpayPaymentId());
            if (!matchesRemoteAmountAndCurrency(tx, remote)) {
                tx.setStatus(STATUS_FAILED);
                tx.setFailureReason("Remote payment amount or currency mismatch during reconciliation");
                tx.setUpdatedAt(now);
                return paymentRepo.save(tx);
            }
            return applyRemotePaymentState(tx, remote, now);
        }

        if (tx.getRazorpayOrderId() != null && !tx.getRazorpayOrderId().isBlank()) {
            List<RazorpayPaymentData> payments = gatewayClient.fetchOrderPayments(tx.getRazorpayOrderId());
            RazorpayPaymentData captured = payments.stream()
                    .filter(p -> "captured".equalsIgnoreCase(p.status()) || p.captured())
                    .findFirst()
                    .orElse(null);
            if (captured != null) {
                if (!matchesRemoteAmountAndCurrency(tx, captured)) {
                    tx.setStatus(STATUS_FAILED);
                    tx.setFailureReason("Order payment amount or currency mismatch during reconciliation");
                    tx.setUpdatedAt(now);
                    return paymentRepo.save(tx);
                }
                return applyRemotePaymentState(tx, captured, now);
            }
            RazorpayPaymentData authorized = payments.stream()
                    .filter(p -> "authorized".equalsIgnoreCase(p.status()))
                    .findFirst()
                    .orElse(null);
            if (authorized != null) {
                return applyRemotePaymentState(tx, authorized, now);
            }
            RazorpayPaymentData failed = payments.stream()
                    .filter(p -> "failed".equalsIgnoreCase(p.status()))
                    .findFirst()
                    .orElse(null);
            if (failed != null && expireStale) {
                return applyRemotePaymentState(tx, failed, now);
            }
        } else if (tx.getRazorpaySubscriptionId() != null && !tx.getRazorpaySubscriptionId().isBlank()) {
            RazorpaySubscriptionData remoteSub = gatewayClient.fetchSubscription(tx.getRazorpaySubscriptionId());
            if (remoteSub != null && remoteSub.status() != null) {
                String rzpSt = remoteSub.status().toLowerCase(Locale.ROOT);
                if ("active".equals(rzpSt)) {
                    // Only recover subscription if Razorpay confirms it entered active status with a valid period
                    tx.setStatus(STATUS_CAPTURED);
                    if (tx.getVerifiedAt() == null) {
                        tx.setVerifiedAt(now);
                    }
                    tx.setFailureReason(null);
                    tx.setUpdatedAt(now);
                    tx = paymentRepo.save(tx);
                    fulfillTransaction(tx, remoteSub);
                    return tx;
                }
                if ("authenticated".equals(rzpSt)) {
                    // Mandate authorized only — do NOT grant entitlement until first payment captures
                    tx.setStatus(STATUS_AUTHORIZED);
                    tx.setUpdatedAt(now);
                    subscriptionRepo.findByRazorpaySubscriptionId(tx.getRazorpaySubscriptionId()).ifPresent(sub -> {
                        if (!sub.isCurrentlyEntitled(now) && !"CANCELLED".equalsIgnoreCase(sub.getStatus())) {
                            sub.setStatus(STATUS_AUTHORIZED);
                            sub.setActive(false);
                            sub.setUpdatedAt(now);
                            subscriptionRepo.save(sub);
                        }
                    });
                    return paymentRepo.save(tx);
                }
                if ("cancelled".equals(rzpSt) || "halted".equals(rzpSt) || "expired".equals(rzpSt)) {
                    tx.setStatus(STATUS_FAILED);
                    tx.setFailureReason("Subscription is " + rzpSt + " at Razorpay");
                    tx.setUpdatedAt(now);
                    return paymentRepo.save(tx);
                }
            }
        }

        if (expireStale && tx.getCreatedAt() != null
                && tx.getCreatedAt().plus(properties.getPendingCheckoutExpiryMinutes(), ChronoUnit.MINUTES).isBefore(now)
                && (STATUS_CREATED.equals(tx.getStatus()) || STATUS_PENDING.equals(tx.getStatus()))) {
            tx.setStatus(STATUS_FAILED);
            tx.setFailureReason("Checkout expired before payment completion");
            tx.setUpdatedAt(now);
            return paymentRepo.save(tx);
        }
        return tx;
    }

    @Transactional
    public RefundRecord reconcilePendingRefundRecord(String refundRecordId) {
        RefundRecord record = refundRepo.findById(refundRecordId).orElse(null);
        if (record == null || !"PENDING".equalsIgnoreCase(record.getStatus())
                || record.getRazorpayRefundId() == null || !properties.isConfigured()) {
            return record;
        }
        RazorpayRefundData remote = gatewayClient.fetchRefund(record.getRazorpayRefundId());
        if (remote == null) {
            return record;
        }
        String normalized = normalizeRefundStatus(remote.status());
        if (!normalized.equalsIgnoreCase(record.getStatus())) {
            record.setStatus(normalized);
            record.setUpdatedAt(Instant.now());
            if ("PROCESSED".equals(normalized)) {
                record.setProcessedAt(Instant.now());
            } else if ("FAILED".equals(normalized)) {
                record.setFailureReason("Refund failed at Razorpay");
            }
            record = refundRepo.save(record);
            if ("PROCESSED".equals(normalized)) {
                final String rzpRefundId = record.getRazorpayRefundId();
                paymentRepo.findByIdForUpdate(record.getPaymentTransactionId()).ifPresent(tx ->
                        recalculateTransactionRefunds(tx, rzpRefundId));
            }
        }
        return record;
    }

    @Transactional
    public int expireGraceAndCancelledSubscriptions() {
        int changed = 0;
        List<UserSubscription> candidates = subscriptionRepo.findByStatusIn(
                List.of("ACTIVE", "CANCELLED", "COMPLETED", "PAST_DUE", "HALTED"));
        for (UserSubscription sub : candidates) {
            String before = sub.getStatus();
            boolean beforeActive = sub.isActive();
            UserSubscription after = normalizeSubscriptionState(sub.getUserId());
            if (after != null && (!Objects.equals(before, after.getStatus()) || beforeActive != after.isActive())) {
                changed++;
            }
        }
        return changed;
    }

    @Transactional
    public Map<String, Object> handleWebhook(String rawBody, String signature, String eventIdHeader) {
        if (!properties.isWebhookConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Razorpay webhook secret is not configured");
        }
        if (!signatureService.verifyWebhookSignature(rawBody, signature)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid Razorpay webhook signature");
        }

        Map<String, Object> root;
        try {
            root = objectMapper.readValue(rawBody, MAP_TYPE);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid webhook JSON payload");
        }

        String eventType = str(root.get("event"));
        if (eventType == null || eventType.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing webhook event type");
        }

        Map<String, Object> payload = mapVal(root.get("payload"));
        Map<String, Object> paymentEntity = mapVal(mapVal(payload.get("payment")).get("entity"));
        Map<String, Object> orderEntity = mapVal(mapVal(payload.get("order")).get("entity"));
        Map<String, Object> subEntity = mapVal(mapVal(payload.get("subscription")).get("entity"));
        Map<String, Object> refundEntity = mapVal(mapVal(payload.get("refund")).get("entity"));

        String paymentId = firstNonBlank(str(paymentEntity.get("id")), str(refundEntity.get("payment_id")));
        String orderId = firstNonBlank(str(paymentEntity.get("order_id")), str(orderEntity.get("id")));
        String subscriptionId = firstNonBlank(
                str(subEntity.get("id")),
                str(paymentEntity.get("subscription_id")));
        Long eventCreatedAtEpoch = nullableLong(root.get("created_at"));

        String payloadHash = signatureService.sha256Hex(rawBody);
        String eventId = deriveWebhookEventId(eventIdHeader, eventType, eventCreatedAtEpoch,
                paymentId, orderId, subscriptionId, payloadHash);

        if (webhookRepo.existsByEventId(eventId)) {
            return Map.of("status", "duplicate_ignored", "eventId", eventId, "event", eventType);
        }

        final RazorpayWebhookEvent initialEvent = new RazorpayWebhookEvent();
        initialEvent.setEventId(eventId);
        initialEvent.setEventType(eventType);
        initialEvent.setPayloadHash(payloadHash);
        initialEvent.setRazorpayPaymentId(paymentId);
        initialEvent.setRazorpayOrderId(orderId);
        initialEvent.setRazorpaySubscriptionId(subscriptionId);
        initialEvent.setEventCreatedAtEpoch(eventCreatedAtEpoch);
        initialEvent.setRazorpayMode(properties.resolveMode());
        initialEvent.setStatus("PROCESSING");
        RazorpayWebhookEvent eventRecord;
        try {
            eventRecord = requiresNewTx.execute(status -> webhookRepo.saveAndFlush(initialEvent));
        } catch (DataIntegrityViolationException dup) {
            return Map.of("status", "duplicate_ignored", "eventId", eventId, "event", eventType);
        }

        try {
            String processingNote = processWebhookEvent(
                    eventType, eventCreatedAtEpoch, paymentEntity, orderEntity, subEntity, refundEntity);
            eventRecord.setStatus("PROCESSED");
            eventRecord.setNote(processingNote);
            eventRecord.setProcessedAt(Instant.now());
            webhookRepo.save(eventRecord);
            return Map.of("status", "processed", "eventId", eventId, "event", eventType);
        } catch (Exception ex) {
            final Long eventRecordId = eventRecord.getId();
            final String errText = truncate(ex.getMessage(), 450);
            requiresNewTx.executeWithoutResult(status -> webhookRepo.findById(eventRecordId).ifPresent(rec -> {
                rec.setStatus("FAILED");
                rec.setProcessingError(errText);
                rec.setProcessedAt(Instant.now());
                webhookRepo.save(rec);
            }));
            throw ex;
        }
    }

    private String processWebhookEvent(
            String eventType,
            Long eventCreatedAtEpoch,
            Map<String, Object> paymentEntity,
            Map<String, Object> orderEntity,
            Map<String, Object> subEntity,
            Map<String, Object> refundEntity) {
        return switch (eventType) {
            case "payment.authorized" -> handlePaymentAuthorizedWebhook(paymentEntity);
            case "payment.captured" -> handlePaymentCapturedWebhook(paymentEntity);
            case "payment.failed" -> handlePaymentFailedWebhook(paymentEntity);
            case "order.paid" -> handleOrderPaidWebhook(orderEntity, paymentEntity);
            case "subscription.authenticated" -> handleSubscriptionAuthenticatedWebhook(subEntity, eventCreatedAtEpoch);
            case "subscription.activated" -> handleSubscriptionActivatedWebhook(subEntity, paymentEntity, eventCreatedAtEpoch);
            case "subscription.charged" -> handleSubscriptionChargedWebhook(subEntity, paymentEntity, eventCreatedAtEpoch);
            case "subscription.pending" -> handleSubscriptionPendingWebhook(subEntity, eventCreatedAtEpoch);
            case "subscription.halted" -> handleSubscriptionHaltedWebhook(subEntity, eventCreatedAtEpoch);
            case "subscription.paused" -> handleSubscriptionPausedWebhook(subEntity, eventCreatedAtEpoch);
            case "subscription.resumed" -> handleSubscriptionResumedWebhook(subEntity, eventCreatedAtEpoch);
            case "subscription.cancelled" -> handleSubscriptionCancelledWebhook(subEntity, eventCreatedAtEpoch);
            case "subscription.completed" -> handleSubscriptionCompletedWebhook(subEntity, eventCreatedAtEpoch);
            case "payment.refunded", "refund.created", "refund.processed", "refund.failed" ->
                    handleRefundWebhook(eventType, paymentEntity, refundEntity);
            default -> "Acknowledged unhandled event type: " + eventType;
        };
    }

    private String handlePaymentAuthorizedWebhook(Map<String, Object> paymentEntity) {
        PaymentTransaction tx = resolveTransactionForPayment(paymentEntity);
        if (tx == null) return "Transaction not found for payment.authorized";
        tx = paymentRepo.findByIdForUpdate(tx.getId()).orElse(tx);
        if (isSettledStatus(tx.getStatus())) {
            return "Ignored out-of-order payment.authorized for settled tx " + tx.getId();
        }
        String paymentId = str(paymentEntity.get("id"));
        if (paymentId != null) tx.setRazorpayPaymentId(paymentId);
        String method = str(paymentEntity.get("method"));
        if (method != null) tx.setPaymentMethod(formatMethod(method));
        tx.setStatus(STATUS_AUTHORIZED);
        tx.setUpdatedAt(Instant.now());
        paymentRepo.save(tx);
        return "Marked AUTHORIZED (awaiting capture)";
    }

    private String handlePaymentCapturedWebhook(Map<String, Object> paymentEntity) {
        PaymentTransaction tx = resolveTransactionForPayment(paymentEntity);
        if (tx == null) return "Transaction not found for payment.captured";
        tx = paymentRepo.findByIdForUpdate(tx.getId()).orElse(tx);

        Long webhookAmt = nullableLong(paymentEntity.get("amount"));
        String webhookCurr = str(paymentEntity.get("currency"));
        if (webhookAmt != null && webhookAmt > 0 && webhookAmt != tx.getAmountPaise()) {
            tx.setStatus(STATUS_FAILED);
            tx.setFailureReason("Webhook captured amount mismatch");
            tx.setUpdatedAt(Instant.now());
            paymentRepo.save(tx);
            return "Rejected captured payment due to amount mismatch";
        }
        if (webhookCurr != null && !webhookCurr.equalsIgnoreCase(tx.getCurrency())) {
            tx.setStatus(STATUS_FAILED);
            tx.setFailureReason("Webhook captured currency mismatch");
            tx.setUpdatedAt(Instant.now());
            paymentRepo.save(tx);
            return "Rejected captured payment due to currency mismatch";
        }

        String paymentId = str(paymentEntity.get("id"));
        if (paymentId != null) tx.setRazorpayPaymentId(paymentId);
        String invoiceId = str(paymentEntity.get("invoice_id"));
        if (invoiceId != null) tx.setRazorpayInvoiceId(invoiceId);
        String method = str(paymentEntity.get("method"));
        if (method != null) tx.setPaymentMethod(formatMethod(method));
        if (STATUS_REFUNDED.equals(tx.getStatus()) || STATUS_PARTIALLY_REFUNDED.equals(tx.getStatus())) {
            paymentRepo.save(tx);
            return "Retained refund status on out-of-order payment.captured";
        }

        boolean alreadyCaptured = STATUS_CAPTURED.equals(tx.getStatus());
        tx.setStatus(STATUS_CAPTURED);
        if (tx.getVerifiedAt() == null) tx.setVerifiedAt(Instant.now());
        tx.setFailureReason(null);
        tx.setUpdatedAt(Instant.now());
        paymentRepo.save(tx);

        if (!alreadyCaptured) {
            fulfillTransaction(tx, null);
        }
        return alreadyCaptured ? "Already captured" : "Captured and fulfilled";
    }

    private String handlePaymentFailedWebhook(Map<String, Object> paymentEntity) {
        PaymentTransaction tx = resolveTransactionForPayment(paymentEntity);
        String errDesc = firstNonBlank(str(paymentEntity.get("error_description")), str(paymentEntity.get("error_reason")));
        if (tx != null) {
            tx = paymentRepo.findByIdForUpdate(tx.getId()).orElse(tx);
            if (!isSettledStatus(tx.getStatus())) {
                String paymentId = str(paymentEntity.get("id"));
                if (paymentId != null) tx.setRazorpayPaymentId(paymentId);
                String method = str(paymentEntity.get("method"));
                if (method != null) tx.setPaymentMethod(formatMethod(method));
                tx.setStatus(STATUS_FAILED);
                tx.setFailureReason(errDesc != null ? errDesc : "Payment failed");
                tx.setUpdatedAt(Instant.now());
                paymentRepo.save(tx);
            }
        }
        String rzpSubId = str(paymentEntity.get("subscription_id"));
        if (rzpSubId != null) {
            subscriptionRepo.findByRazorpaySubscriptionId(rzpSubId).ifPresent(sub -> {
                if ("ACTIVE".equalsIgnoreCase(sub.getStatus())) {
                    applyGracePeriod(sub, "PAST_DUE", errDesc != null ? errDesc : "Renewal payment failed");
                }
            });
        }
        return "Processed payment.failed";
    }

    private String handleOrderPaidWebhook(Map<String, Object> orderEntity, Map<String, Object> paymentEntity) {
        String orderId = str(orderEntity.get("id"));
        if (orderId == null) return "Missing order ID";
        Optional<PaymentTransaction> opt = paymentRepo.findByRazorpayOrderId(orderId);
        if (opt.isEmpty()) return "Order not found: " + orderId;

        PaymentTransaction tx = paymentRepo.findByIdForUpdate(opt.get().getId()).orElse(opt.get());
        if (STATUS_REFUNDED.equals(tx.getStatus()) || STATUS_PARTIALLY_REFUNDED.equals(tx.getStatus())) {
            return "Ignored order.paid on refunded transaction";
        }
        Long paidAmt = firstNonNullLong(nullableLong(orderEntity.get("amount_paid")), nullableLong(paymentEntity.get("amount")));
        if (paidAmt != null && paidAmt > 0 && paidAmt < tx.getAmountPaise()) {
            return "Ignored order.paid with underpaid amount";
        }
        String paymentId = str(paymentEntity.get("id"));
        if (paymentId != null && tx.getRazorpayPaymentId() == null) {
            tx.setRazorpayPaymentId(paymentId);
        }
        boolean alreadyCaptured = STATUS_CAPTURED.equals(tx.getStatus());
        tx.setStatus(STATUS_CAPTURED);
        if (tx.getVerifiedAt() == null) tx.setVerifiedAt(Instant.now());
        tx.setFailureReason(null);
        tx.setUpdatedAt(Instant.now());
        paymentRepo.save(tx);
        if (!alreadyCaptured) {
            fulfillTransaction(tx, null);
        }
        return "Processed order.paid";
    }

    private String handleSubscriptionAuthenticatedWebhook(Map<String, Object> subEntity, Long eventEpoch) {
        String rzpSubId = str(subEntity.get("id"));
        if (rzpSubId == null) return "Missing subscription ID";
        UserSubscription sub = resolveOrAttachSubscriptionFromWebhook(rzpSubId, subEntity);
        if (sub == null) return "No matching user subscription";

        if (isOutOfOrderStaleEvent(sub, eventEpoch)) {
            return "Ignored out-of-order subscription.authenticated";
        }
        String current = sub.getStatus() != null ? sub.getStatus().toUpperCase(Locale.ROOT) : "";
        if ("ACTIVE".equals(current) || "CANCELLED".equals(current)
                || "COMPLETED".equals(current) || "EXPIRED".equals(current) || "REFUNDED".equals(current)) {
            return "Ignored out-of-order subscription.authenticated on " + current + " subscription";
        }

        // Mandate authorization alone NEVER activates entitlement
        sub.setStatus(STATUS_AUTHORIZED);
        sub.setActive(false);
        updateWebhookEpoch(sub, eventEpoch);
        sub.setUpdatedAt(Instant.now());
        subscriptionRepo.save(sub);
        recordSubscriptionHistory(sub.getUserId(), sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                sub.getPrice(), STATUS_AUTHORIZED, rzpSubId, null, null,
                "Initial mandate authenticated; awaiting first captured charge");
        return "Recorded AUTHORIZED mandate without activating entitlement";
    }

    private String handleSubscriptionActivatedWebhook(
            Map<String, Object> subEntity, Map<String, Object> paymentEntity, Long eventEpoch) {
        String rzpSubId = str(subEntity.get("id"));
        if (rzpSubId == null) return "Missing subscription ID";

        UserSubscription sub = resolveOrAttachSubscriptionFromWebhook(rzpSubId, subEntity);
        if (sub == null) return "No matching user subscription";
        if (isOutOfOrderStaleEvent(sub, eventEpoch)) {
            return "Ignored out-of-order subscription.activated";
        }
        String currentStatus = sub.getStatus() != null ? sub.getStatus().toUpperCase(Locale.ROOT) : "";
        if ("CANCELLED".equals(currentStatus) || "EXPIRED".equals(currentStatus) || "REFUNDED".equals(currentStatus)) {
            return "Ignored out-of-order subscription.activated on " + currentStatus + " subscription";
        }
        String remoteStatus = str(subEntity.get("status"));
        if ("authenticated".equalsIgnoreCase(remoteStatus)) {
            return handleSubscriptionAuthenticatedWebhook(subEntity, eventEpoch);
        }
        if (paymentEntity != null && !paymentEntity.isEmpty()) {
            String paySt = str(paymentEntity.get("status"));
            if (paySt != null && !"captured".equalsIgnoreCase(paySt)) {
                return "Deferred activation because attached payment status is " + paySt;
            }
        }

        SubscriptionPlan plan = planRepo.findById(sub.getPlanId()).orElse(null);
        Instant now = Instant.now();
        Instant periodStart = epochToInstant(nullableLong(subEntity.get("current_start")), now);
        Instant periodEnd = epochToInstant(
                nullableLong(subEntity.get("current_end")),
                defaultPeriodEnd(periodStart, sub.getBillingCycle()));
        if (sub.getCurrentPeriodStart() != null && sub.getCurrentPeriodStart().isAfter(periodStart)) {
            return "Ignored stale subscription.activated with older period start";
        }
        Instant chargeAt = epochToInstant(nullableLong(subEntity.get("charge_at")), periodEnd);

        sub.setStatus("ACTIVE");
        sub.setActive(true);
        sub.setAutoRenew(true);
        sub.setCancelAtPeriodEnd(false);
        sub.setGracePeriodEndsAt(null);
        sub.setCurrentPeriodStart(periodStart);
        sub.setCurrentPeriodEnd(periodEnd);
        sub.setNextBillingAt(chargeAt);
        sub.setExpiresAt(periodEnd.toEpochMilli());
        updateWebhookEpoch(sub, eventEpoch);
        sub.setUpdatedAt(now);
        if (paymentEntity != null && str(paymentEntity.get("method")) != null) {
            sub.setPaymentMethod(formatMethod(str(paymentEntity.get("method"))));
        }
        subscriptionRepo.save(sub);
        syncUserPlan(sub.getUserId(), sub.getPlanName());

        if (plan != null) {
            recordSubscriptionHistory(sub.getUserId(), plan.getId(), plan.getName(), sub.getBillingCycle(),
                    sub.getPrice(), "ACTIVE", rzpSubId, periodStart, periodEnd, "Subscription activated");
        }
        return "Subscription activated";
    }

    private String handleSubscriptionChargedWebhook(
            Map<String, Object> subEntity, Map<String, Object> paymentEntity, Long eventEpoch) {
        String rzpSubId = str(subEntity.get("id"));
        if (rzpSubId == null) return "Missing subscription ID";
        UserSubscription sub = resolveOrAttachSubscriptionFromWebhook(rzpSubId, subEntity);
        if (sub == null) return "No matching user subscription";
        if (isOutOfOrderStaleEvent(sub, eventEpoch)) {
            return "Ignored out-of-order subscription.charged";
        }

        Instant now = Instant.now();
        Instant periodStart = epochToInstant(nullableLong(subEntity.get("current_start")), now);
        Instant periodEnd = epochToInstant(
                nullableLong(subEntity.get("current_end")),
                defaultPeriodEnd(periodStart, sub.getBillingCycle()));
        Instant chargeAt = epochToInstant(nullableLong(subEntity.get("charge_at")), periodEnd);

        // Guard against stale renewal event regressing an already newer billing period
        boolean activeAndNewer = "ACTIVE".equalsIgnoreCase(sub.getStatus())
                && sub.getCurrentPeriodEnd() != null
                && sub.getCurrentPeriodEnd().isAfter(periodEnd);

        // Apply scheduled pending plan change if Razorpay plan_id changed on cycle end
        String incomingRzpPlanId = str(subEntity.get("plan_id"));
        if (incomingRzpPlanId != null && !incomingRzpPlanId.equals(sub.getRazorpayPlanId())) {
            sub.setRazorpayPlanId(incomingRzpPlanId);
        }
        if (sub.getPendingPlanId() != null && !sub.getPendingPlanId().isBlank()) {
            SubscriptionPlan pendingPlan = planRepo.findById(sub.getPendingPlanId()).orElse(null);
            if (pendingPlan != null) {
                String pendingCycle = sub.getPendingBillingCycle() != null
                        ? sub.getPendingBillingCycle()
                        : sub.getBillingCycle();
                int newAmt = resolvePlanPriceInr(pendingPlan, pendingCycle);
                sub.setPlanId(pendingPlan.getId());
                sub.setPlanName(pendingPlan.getName());
                sub.setBillingCycle(pendingCycle);
                sub.setPrice("₹" + newAmt);
                sub.setPeriod(cyclePeriodSuffix(pendingCycle));
                sub.setQuality(pendingPlan.getQuality());
                sub.setDevices(pendingPlan.getDevices());
            }
            sub.setPendingPlanId(null);
            sub.setPendingBillingCycle(null);
        }

        String paymentId = paymentEntity != null ? str(paymentEntity.get("id")) : null;
        String invoiceId = paymentEntity != null ? str(paymentEntity.get("invoice_id")) : null;
        String method = paymentEntity != null ? formatMethod(str(paymentEntity.get("method"))) : sub.getPaymentMethod();
        String txIdForSub = sub.getLatestTransactionId();

        if (paymentId != null) {
            PaymentTransaction tx = paymentRepo.findByRazorpayPaymentId(paymentId).orElse(null);
            if (tx == null) {
                tx = paymentRepo.findTopByRazorpaySubscriptionIdOrderByCreatedAtDesc(rzpSubId)
                        .filter(existing -> STATUS_CREATED.equals(existing.getStatus())
                                || STATUS_PENDING.equals(existing.getStatus())
                                || STATUS_AUTHORIZED.equals(existing.getStatus()))
                        .orElse(null);
            }
            if (tx == null) {
                UserAccount user = userRepo.findById(sub.getUserId()).orElse(null);
                SubscriptionPlan plan = planRepo.findById(sub.getPlanId()).orElse(null);
                int amountInr = plan != null ? resolvePlanPriceInr(plan, sub.getBillingCycle()) : parseInr(sub.getPrice());
                if (user != null) {
                    tx = buildTransaction(
                            newTransactionId(), user, "SUBSCRIPTION", sub.getBillingCycle(),
                            sub.getPlanId(), null, sub.getPlanName() + " Renewal",
                            amountInr, amountInr * 100L);
                    tx.setRazorpaySubscriptionId(rzpSubId);
                }
            }
            if (tx != null) {
                tx = paymentRepo.findByIdForUpdate(tx.getId()).orElse(tx);
                tx.setRazorpayPaymentId(paymentId);
                if (invoiceId != null) tx.setRazorpayInvoiceId(invoiceId);
                if (method != null) tx.setPaymentMethod(method);
                if (!STATUS_REFUNDED.equals(tx.getStatus()) && !STATUS_PARTIALLY_REFUNDED.equals(tx.getStatus())) {
                    tx.setStatus(STATUS_CAPTURED);
                }
                if (tx.getVerifiedAt() == null) tx.setVerifiedAt(now);
                tx.setFailureReason(null);
                tx.setUpdatedAt(now);
                tx = paymentRepo.save(tx);
                txIdForSub = tx.getId();
            }
        }

        if (!activeAndNewer) {
            sub.setStatus("ACTIVE");
            sub.setActive(true);
            sub.setAutoRenew(true);
            sub.setCancelAtPeriodEnd(false);
            sub.setGracePeriodEndsAt(null);
            sub.setCurrentPeriodStart(periodStart);
            sub.setCurrentPeriodEnd(periodEnd);
            sub.setNextBillingAt(chargeAt);
            sub.setExpiresAt(periodEnd.toEpochMilli());
            if (method != null) sub.setPaymentMethod(method);
            sub.setLatestTransactionId(txIdForSub);
            updateWebhookEpoch(sub, eventEpoch);
            sub.setUpdatedAt(now);
            subscriptionRepo.save(sub);
            syncUserPlan(sub.getUserId(), sub.getPlanName());

            recordSubscriptionHistory(sub.getUserId(), sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                    sub.getPrice(), "RENEWED", rzpSubId, periodStart, periodEnd,
                    "Subscription charged" + (paymentId != null ? " (" + paymentId + ")" : ""));
        }
        return "Processed subscription.charged";
    }

    private String handleSubscriptionPendingWebhook(Map<String, Object> subEntity, Long eventEpoch) {
        String rzpSubId = str(subEntity.get("id"));
        if (rzpSubId == null) return "Missing subscription ID";
        subscriptionRepo.findByRazorpaySubscriptionId(rzpSubId).ifPresent(sub -> {
            if (isOutOfOrderStaleEvent(sub, eventEpoch)) return;
            updateWebhookEpoch(sub, eventEpoch);
            if ("ACTIVE".equalsIgnoreCase(sub.getStatus())) {
                applyGracePeriod(sub, "PAST_DUE", "Subscription renewal pending payment retry");
            } else if (!"CANCELLED".equalsIgnoreCase(sub.getStatus()) && !"EXPIRED".equalsIgnoreCase(sub.getStatus())) {
                sub.setStatus(STATUS_PENDING);
                sub.setUpdatedAt(Instant.now());
                subscriptionRepo.save(sub);
            }
        });
        return "Processed subscription.pending";
    }

    private String handleSubscriptionHaltedWebhook(Map<String, Object> subEntity, Long eventEpoch) {
        String rzpSubId = str(subEntity.get("id"));
        if (rzpSubId == null) return "Missing subscription ID";
        subscriptionRepo.findByRazorpaySubscriptionId(rzpSubId).ifPresent(sub -> {
            if (isOutOfOrderStaleEvent(sub, eventEpoch)) return;
            updateWebhookEpoch(sub, eventEpoch);
            applyGracePeriod(sub, "HALTED", "Subscription halted after failed renewal attempts");
        });
        return "Processed subscription.halted";
    }

    private String handleSubscriptionPausedWebhook(Map<String, Object> subEntity, Long eventEpoch) {
        String rzpSubId = str(subEntity.get("id"));
        if (rzpSubId == null) return "Missing subscription ID";
        subscriptionRepo.findByRazorpaySubscriptionId(rzpSubId).ifPresent(sub -> {
            if (isOutOfOrderStaleEvent(sub, eventEpoch)) return;
            updateWebhookEpoch(sub, eventEpoch);
            sub.setStatus("PAUSED");
            sub.setActive(false);
            sub.setAutoRenew(false);
            sub.setNextBillingAt(null);
            sub.setUpdatedAt(Instant.now());
            subscriptionRepo.save(sub);
            syncUserPlan(sub.getUserId(), "FREE");
            recordSubscriptionHistory(sub.getUserId(), sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                    sub.getPrice(), "PAUSED", rzpSubId, sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd(),
                    "Subscription paused");
        });
        return "Processed subscription.paused";
    }

    private String handleSubscriptionResumedWebhook(Map<String, Object> subEntity, Long eventEpoch) {
        String rzpSubId = str(subEntity.get("id"));
        if (rzpSubId == null) return "Missing subscription ID";
        subscriptionRepo.findByRazorpaySubscriptionId(rzpSubId).ifPresent(sub -> {
            if (isOutOfOrderStaleEvent(sub, eventEpoch)) return;
            Instant now = Instant.now();
            Instant periodEnd = epochToInstant(nullableLong(subEntity.get("current_end")), sub.getCurrentPeriodEnd());
            if (periodEnd != null && periodEnd.isAfter(now)) {
                updateWebhookEpoch(sub, eventEpoch);
                sub.setStatus("ACTIVE");
                sub.setActive(true);
                sub.setAutoRenew(true);
                sub.setCurrentPeriodEnd(periodEnd);
                sub.setExpiresAt(periodEnd.toEpochMilli());
                sub.setNextBillingAt(epochToInstant(nullableLong(subEntity.get("charge_at")), periodEnd));
                sub.setUpdatedAt(now);
                subscriptionRepo.save(sub);
                syncUserPlan(sub.getUserId(), sub.getPlanName());
                recordSubscriptionHistory(sub.getUserId(), sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                        sub.getPrice(), "RESUMED", rzpSubId, sub.getCurrentPeriodStart(), periodEnd,
                        "Subscription resumed");
            }
        });
        return "Processed subscription.resumed";
    }

    private String handleSubscriptionCancelledWebhook(Map<String, Object> subEntity, Long eventEpoch) {
        String rzpSubId = str(subEntity.get("id"));
        if (rzpSubId == null) return "Missing subscription ID";
        subscriptionRepo.findByRazorpaySubscriptionId(rzpSubId).ifPresent(sub -> {
            if (isOutOfOrderStaleEvent(sub, eventEpoch)) return;
            Instant now = Instant.now();
            Instant endedAt = epochToInstant(nullableLong(subEntity.get("ended_at")), null);
            Instant currentEnd = epochToInstant(nullableLong(subEntity.get("current_end")), sub.getCurrentPeriodEnd());
            boolean stillInPaidPeriod = (endedAt == null || endedAt.isAfter(now))
                    && currentEnd != null && currentEnd.isAfter(now);

            sub.setStatus("CANCELLED");
            sub.setAutoRenew(false);
            sub.setCancelAtPeriodEnd(stillInPaidPeriod);
            sub.setCancelledAt(now);
            sub.setNextBillingAt(null);
            if (currentEnd != null) {
                sub.setCurrentPeriodEnd(currentEnd);
                sub.setExpiresAt(currentEnd.toEpochMilli());
            } else if (!stillInPaidPeriod) {
                sub.setExpiresAt(now.toEpochMilli());
            }
            sub.setActive(stillInPaidPeriod);
            updateWebhookEpoch(sub, eventEpoch);
            sub.setUpdatedAt(now);
            subscriptionRepo.save(sub);

            if (!stillInPaidPeriod) {
                syncUserPlan(sub.getUserId(), "FREE");
            }
            recordSubscriptionHistory(sub.getUserId(), sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                    sub.getPrice(), "CANCELLED", rzpSubId, sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd(),
                    stillInPaidPeriod ? "Cancelled at cycle end (paid-through active)" : "Cancelled immediately");
        });
        return "Processed subscription.cancelled";
    }

    private String handleSubscriptionCompletedWebhook(Map<String, Object> subEntity, Long eventEpoch) {
        String rzpSubId = str(subEntity.get("id"));
        if (rzpSubId == null) return "Missing subscription ID";
        subscriptionRepo.findByRazorpaySubscriptionId(rzpSubId).ifPresent(sub -> {
            if (isOutOfOrderStaleEvent(sub, eventEpoch)) return;
            Instant now = Instant.now();
            Instant currentEnd = epochToInstant(nullableLong(subEntity.get("current_end")), sub.getCurrentPeriodEnd());
            boolean stillValid = currentEnd != null && currentEnd.isAfter(now);
            sub.setStatus(stillValid ? "COMPLETED" : "EXPIRED");
            sub.setAutoRenew(false);
            sub.setNextBillingAt(null);
            sub.setActive(stillValid);
            if (!stillValid) {
                syncUserPlan(sub.getUserId(), "FREE");
            }
            updateWebhookEpoch(sub, eventEpoch);
            sub.setUpdatedAt(now);
            subscriptionRepo.save(sub);
            recordSubscriptionHistory(sub.getUserId(), sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                    sub.getPrice(), sub.getStatus(), rzpSubId, sub.getCurrentPeriodStart(), currentEnd,
                    "Subscription billing cycle completed");
        });
        return "Processed subscription.completed";
    }

    private String handleRefundWebhook(
            String eventType, Map<String, Object> paymentEntity, Map<String, Object> refundEntity) {
        String paymentId = firstNonBlank(str(refundEntity.get("payment_id")), str(paymentEntity.get("id")));
        if (paymentId == null) return "Missing payment ID in refund webhook";

        Optional<PaymentTransaction> opt = paymentRepo.findByRazorpayPaymentId(paymentId);
        if (opt.isEmpty()) return "Transaction not found for refunded payment " + paymentId;

        PaymentTransaction tx = paymentRepo.findByIdForUpdate(opt.get().getId()).orElse(opt.get());
        Instant now = Instant.now();
        String refundId = str(refundEntity.get("id"));
        Long refundAmt = firstNonNullLong(nullableLong(refundEntity.get("amount")), tx.getAmountPaise());
        String rawStatus = firstNonBlank(str(refundEntity.get("status")),
                "refund.failed".equals(eventType) ? "failed"
                        : ("refund.created".equals(eventType) ? "pending" : "processed"));
        String normalizedStatus = normalizeRefundStatus(rawStatus);

        if (refundId != null) {
            RefundRecord record = refundRepo.findByRazorpayRefundId(refundId).orElseGet(() -> {
                RefundRecord r = new RefundRecord();
                r.setId(newRefundId());
                r.setPaymentTransactionId(tx.getId());
                r.setUserId(tx.getUserId());
                r.setRazorpayPaymentId(paymentId);
                r.setRazorpayRefundId(refundId);
                r.setAmountPaise(refundAmt != null ? refundAmt : tx.getAmountPaise());
                r.setCurrency(tx.getCurrency());
                r.setRefundType(r.getAmountPaise() < tx.getAmountPaise() ? "PARTIAL" : "FULL");
                r.setReason("Razorpay webhook: " + eventType);
                r.setRazorpayMode(tx.getRazorpayMode());
                return r;
            });
            // Don't downgrade an already PROCESSED refund if refund.created arrives out-of-order
            if (!"PROCESSED".equalsIgnoreCase(record.getStatus())) {
                record.setStatus(normalizedStatus);
                if ("PROCESSED".equals(normalizedStatus)) {
                    record.setProcessedAt(now);
                    record.setFailureReason(null);
                } else if ("FAILED".equals(normalizedStatus)) {
                    record.setFailureReason("Refund failed at Razorpay");
                }
                record.setUpdatedAt(now);
                refundRepo.save(record);
            }
        }

        if ("PROCESSED".equals(normalizedStatus)) {
            if (refundId != null) {
                recalculateTransactionRefunds(tx, refundId);
            } else {
                tx.setRefundedAmountPaise(refundAmt != null ? refundAmt : tx.getAmountPaise());
                tx.setStatus(tx.getRefundedAmountPaise() >= tx.getAmountPaise() ? STATUS_REFUNDED : STATUS_PARTIALLY_REFUNDED);
                tx.setRefundedAt(now);
                tx.setUpdatedAt(now);
                paymentRepo.save(tx);
                if (STATUS_REFUNDED.equals(tx.getStatus())) {
                    revokeEntitlementsForRefundedTransaction(tx);
                }
            }
        }
        return "Processed " + eventType + " (" + normalizedStatus + ")";
    }

    @Transactional
    public SubscriptionManagementResponse getSubscriptionManagement(Long userId) {
        UserSubscription sub = normalizeSubscriptionState(userId);
        List<SubscriptionHistoryResponse> history = subHistoryRepo.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(h -> new SubscriptionHistoryResponse(
                        h.getId(), h.getPlanId(), h.getPlanName(), h.getBillingCycle(),
                        h.getAmount(), h.getStatus(), h.getRazorpaySubscriptionId(),
                        h.getPeriodStart(), h.getPeriodEnd(), h.getNote(), h.getCreatedAt()))
                .toList();

        if (sub == null) {
            return new SubscriptionManagementResponse(null, false, false, history);
        }
        Instant now = Instant.now();
        boolean entitled = sub.isCurrentlyEntitled(now);
        boolean graceActive = ("PAST_DUE".equalsIgnoreCase(sub.getStatus()) || "HALTED".equalsIgnoreCase(sub.getStatus()))
                && sub.getGracePeriodEndsAt() != null
                && sub.getGracePeriodEndsAt().isAfter(now);
        SubscriptionPlan plan = planRepo.findById(sub.getPlanId()).orElse(null);
        ActiveSubscriptionResponse snapshot = DtoMapper.toSubscriptionSnapshotResponse(sub, plan, entitled);
        return new SubscriptionManagementResponse(snapshot, entitled, graceActive, history);
    }

    @Transactional
    public ActiveSubscriptionResponse getCurrentSubscription(Long userId) {
        UserSubscription sub = normalizeSubscriptionState(userId);
        if (sub == null) return null;
        SubscriptionPlan plan = planRepo.findById(sub.getPlanId()).orElse(null);
        return DtoMapper.toActiveSubscriptionResponse(sub, plan);
    }

    @Transactional
    public ActiveSubscriptionResponse cancelSubscription(Long userId, boolean cancelAtPeriodEnd) {
        UserSubscription sub = subscriptionRepo.findByUserId(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No subscription found for your account"));

        if ("EXPIRED".equalsIgnoreCase(sub.getStatus()) || "REFUNDED".equalsIgnoreCase(sub.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Subscription is already " + sub.getStatus().toLowerCase(Locale.ROOT));
        }

        Instant now = Instant.now();
        Instant paidThrough = sub.getCurrentPeriodEnd() != null
                ? sub.getCurrentPeriodEnd()
                : (sub.getExpiresAt() != null && sub.getExpiresAt() > 0 ? Instant.ofEpochMilli(sub.getExpiresAt()) : now);

        if (sub.getRazorpaySubscriptionId() != null && !sub.getRazorpaySubscriptionId().isBlank()
                && properties.isConfigured()) {
            RazorpaySubscriptionData rzpSub = gatewayClient.cancelSubscription(
                    sub.getRazorpaySubscriptionId(), cancelAtPeriodEnd);
            if (rzpSub.currentEndEpochSeconds() != null) {
                paidThrough = Instant.ofEpochSecond(rzpSub.currentEndEpochSeconds());
            }
        }

        boolean keepAccessUntilEnd = cancelAtPeriodEnd && paidThrough.isAfter(now);
        sub.setStatus("CANCELLED");
        sub.setAutoRenew(false);
        sub.setCancelAtPeriodEnd(keepAccessUntilEnd);
        sub.setCancelledAt(now);
        sub.setNextBillingAt(null);
        sub.setCurrentPeriodEnd(paidThrough);
        sub.setExpiresAt(keepAccessUntilEnd ? paidThrough.toEpochMilli() : now.toEpochMilli());
        sub.setActive(keepAccessUntilEnd);
        sub.setUpdatedAt(now);
        sub = subscriptionRepo.save(sub);

        if (!keepAccessUntilEnd) {
            syncUserPlan(userId, "FREE");
        }

        recordSubscriptionHistory(userId, sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                sub.getPrice(), "CANCELLED", sub.getRazorpaySubscriptionId(),
                sub.getCurrentPeriodStart(), paidThrough,
                keepAccessUntilEnd ? "Cancelled — active until paid period end" : "Cancelled immediately");

        SubscriptionPlan plan = planRepo.findById(sub.getPlanId()).orElse(null);
        return DtoMapper.toSubscriptionSnapshotResponse(sub, plan, keepAccessUntilEnd);
    }

    public List<PaymentHistoryItemResponse> getPaymentHistory(Long userId) {
        return paymentRepo.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toPaymentHistoryItem)
                .toList();
    }

    public List<MediaPurchaseResponse> getUserPurchases(Long userId) {
        Instant now = Instant.now();
        return purchaseRepo.findByUserIdOrderByPurchasedAtDesc(userId).stream()
                .map(p -> {
                    String title = mediaRepo.findById(p.getMediaId()).map(MediaItem::getTitle).orElse(p.getMediaId());
                    return new MediaPurchaseResponse(
                            p.getId(),
                            p.getMediaId(),
                            title,
                            p.getPurchaseType(),
                            "₹" + (p.getAmountPaise() / 100),
                            p.getPurchasedAt(),
                            p.getExpiresAt(),
                            p.isCurrentlyEntitled(now)
                    );
                })
                .toList();
    }

    public List<RefundRecordResponse> getRefundsForTransaction(Long userId, boolean isAdmin, String transactionId) {
        PaymentTransaction tx = paymentRepo.findById(transactionId.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
        if (!isAdmin && !Objects.equals(tx.getUserId(), userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied to this payment transaction");
        }
        return refundRepo.findByPaymentTransactionIdOrderByCreatedAtDesc(tx.getId()).stream()
                .map(this::toRefundResponse)
                .toList();
    }

    public List<WebhookEventLogResponse> getRecentWebhookLogs() {
        return webhookRepo.findTop100ByOrderByReceivedAtDesc().stream()
                .map(w -> new WebhookEventLogResponse(
                        w.getId(), w.getEventId(), w.getEventType(),
                        w.getRazorpayPaymentId(), w.getRazorpayOrderId(), w.getRazorpaySubscriptionId(),
                        w.getStatus(), w.getNote(), w.getProcessingError(), w.getRazorpayMode(),
                        w.getReceivedAt(), w.getProcessedAt()))
                .toList();
    }

    @Transactional
    public EntitlementCheckResponse checkMediaEntitlement(Long userId, String mediaId) {
        MediaItem media = mediaRepo.findById(mediaId)
                .filter(MediaItem::isAvailableToUsers)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media title not found"));
        String tier = media.getAccessTier() != null ? media.getAccessTier().toUpperCase(Locale.ROOT) : "FREE";
        if ("FREE".equals(tier)) {
            return new EntitlementCheckResponse(media.getId(), tier, true, "FREE_CONTENT",
                    userId != null && hasActiveSubscription(userId), false,
                    media.getPurchasePrice(), media.getRentalPrice(), media.getRentalHours());
        }
        if (userId == null) {
            return new EntitlementCheckResponse(media.getId(), tier, false, "AUTH_REQUIRED",
                    false, false, media.getPurchasePrice(), media.getRentalPrice(), media.getRentalHours());
        }
        boolean hasSub = hasActiveSubscription(userId);
        boolean hasPurchase = hasValidMediaPurchase(userId, media.getId());
        boolean entitled = hasSub || hasPurchase;
        String reason = hasSub ? "ACTIVE_SUBSCRIPTION" : (hasPurchase ? "PURCHASED_OR_RENTED" : "PAYMENT_REQUIRED");
        return new EntitlementCheckResponse(media.getId(), tier, entitled, reason,
                hasSub, hasPurchase, media.getPurchasePrice(), media.getRentalPrice(), media.getRentalHours());
    }

    @Transactional
    public boolean hasActiveSubscription(Long userId) {
        if (userId == null) return false;
        UserSubscription sub = normalizeSubscriptionState(userId);
        return sub != null && sub.isCurrentlyEntitled(Instant.now());
    }

    @Transactional
    public boolean hasMediaAccess(Long userId, MediaItem media, boolean isAdmin) {
        if (isAdmin) return true;
        if (media == null) return false;
        String tier = media.getAccessTier() != null ? media.getAccessTier().toUpperCase(Locale.ROOT) : "FREE";
        if ("FREE".equals(tier)) return true;
        if (userId == null) return false;
        return hasActiveSubscription(userId) || hasValidMediaPurchase(userId, media.getId());
    }

    public boolean hasValidMediaPurchase(Long userId, String mediaId) {
        if (userId == null || mediaId == null) return false;
        Instant now = Instant.now();
        return purchaseRepo.findByUserIdAndMediaIdOrderByPurchasedAtDesc(userId, mediaId).stream()
                .anyMatch(p -> p.isCurrentlyEntitled(now));
    }

    @Transactional
    public PaymentTransaction refundPaymentForAdmin(String transactionId) {
        issueRefund(transactionId, new IssueRefundRequest(null, "Admin full refund", null), null);
        return paymentRepo.findById(transactionId.trim()).orElseThrow();
    }

    @Transactional
    public RefundRecordResponse issueRefund(
            String transactionId, IssueRefundRequest request, String headerIdempotencyKey) {
        PaymentTransaction tx = paymentRepo.findByIdForUpdate(transactionId.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment transaction not found"));

        String idempKey = normalizeIdempotencyKey(
                firstNonBlank(headerIdempotencyKey, request != null ? request.idempotencyKey() : null));
        if (idempKey != null) {
            Optional<RefundRecord> existingByKey = refundRepo.findByIdempotencyKey(idempKey);
            if (existingByKey.isPresent()) {
                RefundRecord existing = existingByKey.get();
                if (!existing.getPaymentTransactionId().equals(tx.getId())) {
                    throw new ApiException(HttpStatus.CONFLICT, "Refund idempotency key already used for another transaction");
                }
                return toRefundResponse(existing);
            }
        }

        if (STATUS_REFUNDED.equalsIgnoreCase(tx.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment is already fully refunded");
        }
        if (!STATUS_CAPTURED.equalsIgnoreCase(tx.getStatus())
                && !STATUS_PARTIALLY_REFUNDED.equalsIgnoreCase(tx.getStatus())
                && !"Paid".equalsIgnoreCase(tx.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only captured payments can be refunded");
        }

        long txTotal = tx.getAmountPaise() > 0 ? tx.getAmountPaise() : tx.getAmountValue() * 100L;
        long alreadyRefunded = refundRepo.findByPaymentTransactionIdOrderByCreatedAtDesc(tx.getId()).stream()
                .filter(r -> "PROCESSED".equalsIgnoreCase(r.getStatus()))
                .mapToLong(RefundRecord::getAmountPaise)
                .sum();
        alreadyRefunded = Math.max(alreadyRefunded, tx.getRefundedAmountPaise());
        long remaining = txTotal - alreadyRefunded;
        if (remaining <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment has no remaining refundable balance");
        }

        Long requested = request != null ? request.amountPaise() : null;
        if (requested != null && requested <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Refund amount must be greater than zero");
        }
        long refundAmountPaise = requested != null ? requested : remaining;
        if (refundAmountPaise > remaining) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Requested refund exceeds remaining refundable amount of " + (remaining / 100.0) + " " + tx.getCurrency());
        }

        String reason = firstNonBlank(request != null ? request.reason() : null, "Admin refund");
        String refundType = refundAmountPaise < txTotal ? "PARTIAL" : "FULL";

        ensureGatewayReady();
        if (tx.getRazorpayPaymentId() == null || tx.getRazorpayPaymentId().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot issue Razorpay refund: payment ID is missing");
        }

        RazorpayRefundData gatewayRefund = gatewayClient.refundPayment(
                tx.getRazorpayPaymentId(),
                refundAmountPaise,
                Map.of(
                        "transactionId", tx.getId(),
                        "refundType", refundType,
                        "reason", truncate(reason, 200)
                ));

        RazorpayRefundData verifiedRefund = gatewayRefund;
        if (gatewayRefund.id() != null && !gatewayRefund.id().isBlank()) {
            try {
                RazorpayRefundData fetched = gatewayClient.fetchRefund(gatewayRefund.id());
                if (fetched != null) {
                    verifiedRefund = fetched;
                }
            } catch (Exception ignored) {
                // Keep initial Razorpay refund response if fetch transiently fails; reconciliation will poll pending
            }
        }

        Instant now = Instant.now();
        String finalStatus = normalizeRefundStatus(verifiedRefund.status());
        RefundRecord record = new RefundRecord();
        record.setId(newRefundId());
        record.setPaymentTransactionId(tx.getId());
        record.setUserId(tx.getUserId());
        record.setRazorpayPaymentId(tx.getRazorpayPaymentId());
        record.setRazorpayRefundId(verifiedRefund.id());
        record.setIdempotencyKey(idempKey);
        record.setAmountPaise(verifiedRefund.amount() > 0 ? verifiedRefund.amount() : refundAmountPaise);
        record.setCurrency(firstNonBlank(verifiedRefund.currency(), tx.getCurrency()));
        record.setRefundType(refundType);
        record.setStatus(finalStatus);
        record.setReason(reason);
        if ("FAILED".equals(finalStatus)) {
            record.setFailureReason("Refund failed at Razorpay");
        }
        record.setRazorpayMode(tx.getRazorpayMode() != null ? tx.getRazorpayMode() : properties.resolveMode());
        if ("PROCESSED".equals(finalStatus)) {
            record.setProcessedAt(now);
        }
        record.setUpdatedAt(now);
        try {
            record = refundRepo.saveAndFlush(record);
        } catch (DataIntegrityViolationException dup) {
            if (idempKey != null) {
                return refundRepo.findByIdempotencyKey(idempKey)
                        .map(this::toRefundResponse)
                        .orElseThrow(() -> dup);
            }
            throw dup;
        }

        if ("PROCESSED".equals(finalStatus)) {
            recalculateTransactionRefunds(tx, record.getRazorpayRefundId());
        }
        return toRefundResponse(record);
    }

    @Transactional
    public RefundRecordResponse verifyRefundStatus(String refundRecordId) {
        ensureGatewayReady();
        RefundRecord record = refundRepo.findById(refundRecordId.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Refund record not found"));
        if (record.getRazorpayRefundId() == null || record.getRazorpayRefundId().isBlank()) {
            return toRefundResponse(record);
        }
        RazorpayRefundData remote = gatewayClient.fetchRefund(record.getRazorpayRefundId());
        if (remote != null) {
            String normalized = normalizeRefundStatus(remote.status());
            Instant now = Instant.now();
            record.setStatus(normalized);
            if ("PROCESSED".equals(normalized) && record.getProcessedAt() == null) {
                record.setProcessedAt(now);
            } else if ("FAILED".equals(normalized)) {
                record.setFailureReason("Refund failed at Razorpay");
            }
            record.setUpdatedAt(now);
            record = refundRepo.save(record);
            if ("PROCESSED".equals(normalized)) {
                final String rzpRefundId = record.getRazorpayRefundId();
                paymentRepo.findByIdForUpdate(record.getPaymentTransactionId()).ifPresent(tx ->
                        recalculateTransactionRefunds(tx, rzpRefundId));
            }
        }
        return toRefundResponse(record);
    }

    // --- INTERNAL HELPERS ---

    private CheckoutSessionResponse reuseIdempotentOrder(
            PaymentTransaction existing, UserAccount user, String expectedType,
            String expectedPlanId, String expectedMediaId, String expectedCycle,
            String planName, String mediaTitle, String description) {
        String activeMode = properties.resolveMode();
        if (existing.getRazorpayMode() != null && !existing.getRazorpayMode().equalsIgnoreCase(activeMode)) {
            throw new ApiException(HttpStatus.CONFLICT, "Idempotency key used in a different Razorpay mode");
        }
        boolean matches = Objects.equals(existing.getPaymentType(), expectedType)
                && Objects.equals(existing.getPlanId(), expectedPlanId)
                && Objects.equals(existing.getMediaId(), expectedMediaId)
                && Objects.equals(existing.getBillingCycle(), expectedCycle);
        if (!matches) {
            throw new ApiException(HttpStatus.CONFLICT, "Idempotency key already used for a different payment request");
        }
        String flowType = existing.getRazorpaySubscriptionId() != null && existing.getRazorpayOrderId() == null
                ? "SUBSCRIPTION" : "ORDER";
        return toCheckoutSessionResponse(existing, user, planName, mediaTitle, description, flowType);
    }

    private CheckoutSessionResponse toCheckoutSessionResponse(
            PaymentTransaction tx, UserAccount user, String planName, String mediaTitle, String description, String flowType) {
        return new CheckoutSessionResponse(
                tx.getId(), flowType, properties.getKeyId(),
                tx.getRazorpayMode() != null ? tx.getRazorpayMode() : properties.resolveMode(),
                tx.getCurrency(), tx.getAmountPaise(), tx.getAmount(),
                tx.getRazorpayOrderId(), tx.getRazorpaySubscriptionId(),
                tx.getPlanId(), planName, tx.getBillingCycle(),
                tx.getMediaId(), mediaTitle, properties.getBrandName(), description,
                user.getName(), user.getEmail(), user.getPhone(), tx.getStatus()
        );
    }

    private void applyCustomerContactIfPresent(UserAccount user, String rawContact) {
        if (rawContact == null || rawContact.isBlank()) {
            return;
        }
        String trimmed = rawContact.trim();
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.length() < 10 || digits.length() > 15) {
            return;
        }
        String normalized = digits.length() == 10 ? "+91" + digits : (trimmed.startsWith("+") ? "+" + digits : "+" + digits);
        if (!normalized.equals(user.getPhone())) {
            user.setPhone(normalized);
            userRepo.save(user);
        }
    }

    private void validateRemotePaymentAgainstTransaction(
            PaymentTransaction tx, RazorpayPaymentData remotePayment, String expectedPaymentId) {
        if (remotePayment == null) {
            failTransaction(tx, "Unable to fetch payment details from Razorpay");
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Unable to verify payment with Razorpay");
        }
        if (remotePayment.id() != null && !remotePayment.id().isBlank() && !remotePayment.id().equals(expectedPaymentId)) {
            failTransaction(tx, "Payment ID mismatch with Razorpay record");
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment ID mismatch");
        }
        if (remotePayment.amount() != tx.getAmountPaise()) {
            failTransaction(tx, "Paid amount mismatch: expected " + tx.getAmountPaise() + " paise, got " + remotePayment.amount());
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment amount mismatch");
        }
        if (remotePayment.currency() == null || !remotePayment.currency().equalsIgnoreCase(tx.getCurrency())) {
            failTransaction(tx, "Currency mismatch: expected " + tx.getCurrency() + ", got " + remotePayment.currency());
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment currency mismatch");
        }
        if (tx.getRazorpayOrderId() != null && !tx.getRazorpayOrderId().isBlank()
                && remotePayment.orderId() != null && !remotePayment.orderId().isBlank()
                && !remotePayment.orderId().equals(tx.getRazorpayOrderId())) {
            failTransaction(tx, "Order ID mismatch in Razorpay payment record");
            throw new ApiException(HttpStatus.BAD_REQUEST, "Order ID mismatch");
        }
        if (tx.getRazorpaySubscriptionId() != null && !tx.getRazorpaySubscriptionId().isBlank()
                && remotePayment.subscriptionId() != null && !remotePayment.subscriptionId().isBlank()
                && !remotePayment.subscriptionId().equals(tx.getRazorpaySubscriptionId())) {
            failTransaction(tx, "Subscription ID mismatch in Razorpay payment record");
            throw new ApiException(HttpStatus.BAD_REQUEST, "Subscription ID mismatch");
        }
    }

    private void failTransaction(PaymentTransaction tx, String reason) {
        tx.setStatus(STATUS_FAILED);
        tx.setFailureReason(truncate(reason, 480));
        tx.setUpdatedAt(Instant.now());
        paymentRepo.save(tx);
    }

    private boolean matchesRemoteAmountAndCurrency(PaymentTransaction tx, RazorpayPaymentData remote) {
        if (remote == null) return false;
        if (remote.amount() != tx.getAmountPaise()) return false;
        return remote.currency() != null && remote.currency().equalsIgnoreCase(tx.getCurrency());
    }

    private PaymentTransaction applyRemotePaymentState(PaymentTransaction tx, RazorpayPaymentData remote, Instant now) {
        if (remote.id() != null && !remote.id().isBlank()) {
            Optional<PaymentTransaction> conflict = paymentRepo.findByRazorpayPaymentId(remote.id());
            if (conflict.isEmpty() || conflict.get().getId().equals(tx.getId())) {
                tx.setRazorpayPaymentId(remote.id());
            }
        }
        if (remote.invoiceId() != null && !remote.invoiceId().isBlank()) {
            tx.setRazorpayInvoiceId(remote.invoiceId());
        }
        if (remote.method() != null && !remote.method().isBlank()) {
            tx.setPaymentMethod(formatMethod(remote.method()));
        }
        String mapped = mapRazorpayPaymentStatus(remote);
        if (!mapped.equals(tx.getStatus())) {
            tx.setStatus(mapped);
            tx.setUpdatedAt(now);
            if (STATUS_CAPTURED.equals(mapped)) {
                if (tx.getVerifiedAt() == null) tx.setVerifiedAt(now);
                tx.setFailureReason(null);
                tx = paymentRepo.save(tx);
                fulfillTransaction(tx, null);
                return tx;
            }
            if (STATUS_FAILED.equals(mapped)) {
                tx.setFailureReason(firstNonBlank(remote.errorDescription(), "Payment failed at Razorpay"));
            }
            return paymentRepo.save(tx);
        }
        return tx;
    }

    private void recalculateTransactionRefunds(PaymentTransaction tx, String latestRefundId) {
        Instant now = Instant.now();
        long txTotal = tx.getAmountPaise() > 0 ? tx.getAmountPaise() : tx.getAmountValue() * 100L;
        long totalRefunded = refundRepo.findByPaymentTransactionIdOrderByCreatedAtDesc(tx.getId()).stream()
                .filter(r -> "PROCESSED".equalsIgnoreCase(r.getStatus()))
                .mapToLong(RefundRecord::getAmountPaise)
                .sum();
        totalRefunded = Math.min(txTotal, totalRefunded);

        tx.setRefundedAmountPaise(totalRefunded);
        if (latestRefundId != null) {
            tx.setRefundId(latestRefundId);
        }
        tx.setRefundedAt(now);
        tx.setStatus(totalRefunded >= txTotal ? STATUS_REFUNDED : STATUS_PARTIALLY_REFUNDED);
        tx.setUpdatedAt(now);
        paymentRepo.save(tx);

        if (STATUS_REFUNDED.equals(tx.getStatus())) {
            revokeEntitlementsForRefundedTransaction(tx);
        }
    }

    private void revokeEntitlementsForRefundedTransaction(PaymentTransaction tx) {
        revokePurchaseForTransaction(tx.getId());

        if ("SUBSCRIPTION".equalsIgnoreCase(tx.getPaymentType()) && tx.getUserId() != null) {
            subscriptionRepo.findByLatestTransactionId(tx.getId())
                    .or(() -> tx.getRazorpaySubscriptionId() != null
                            ? subscriptionRepo.findByRazorpaySubscriptionId(tx.getRazorpaySubscriptionId())
                            : Optional.empty())
                    .ifPresent(sub -> {
                        if (Objects.equals(sub.getUserId(), tx.getUserId())) {
                            Instant now = Instant.now();
                            sub.setStatus(STATUS_REFUNDED);
                            sub.setActive(false);
                            sub.setAutoRenew(false);
                            sub.setCancelAtPeriodEnd(false);
                            sub.setCancelledAt(now);
                            sub.setNextBillingAt(null);
                            sub.setGracePeriodEndsAt(null);
                            sub.setExpiresAt(now.toEpochMilli());
                            sub.setUpdatedAt(now);
                            subscriptionRepo.save(sub);
                            syncUserPlan(sub.getUserId(), "FREE");
                            recordSubscriptionHistory(sub.getUserId(), sub.getPlanId(), sub.getPlanName(),
                                    sub.getBillingCycle(), sub.getPrice(), STATUS_REFUNDED, sub.getRazorpaySubscriptionId(),
                                    sub.getCurrentPeriodStart(), now, "Entitlement revoked due to full refund (" + tx.getId() + ")");
                        }
                    });
        }
    }

    private void fulfillTransaction(PaymentTransaction tx, RazorpaySubscriptionData preloadedSub) {
        if ("MOVIE_PURCHASE".equals(tx.getPaymentType()) || "MOVIE_RENTAL".equals(tx.getPaymentType())) {
            if (purchaseRepo.findByPaymentTransactionId(tx.getId()).isPresent()) {
                return;
            }
            MediaItem media = mediaRepo.findById(tx.getMediaId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media title not found"));
            boolean isRent = "MOVIE_RENTAL".equals(tx.getPaymentType());
            int rentalHours = media.getRentalHours() != null && media.getRentalHours() > 0 ? media.getRentalHours() : 48;
            Instant now = Instant.now();

            MediaPurchase purchase = new MediaPurchase();
            purchase.setUserId(tx.getUserId());
            purchase.setMediaId(media.getId());
            purchase.setPurchaseType(isRent ? "RENT" : "BUY");
            purchase.setPaymentTransactionId(tx.getId());
            purchase.setAmountPaise(tx.getAmountPaise());
            purchase.setCurrency(tx.getCurrency());
            purchase.setRazorpayMode(tx.getRazorpayMode());
            purchase.setActive(true);
            purchase.setPurchasedAt(now);
            purchase.setExpiresAt(isRent ? now.plus(rentalHours, ChronoUnit.HOURS) : null);
            try {
                purchaseRepo.saveAndFlush(purchase);
            } catch (DataIntegrityViolationException ignored) {
                return;
            }

            recordActivity("star", isRent ? "Movie Rented" : "Movie Purchased",
                    media.getTitle() + " (" + tx.getAmount() + ")", "text-emerald-400");
            return;
        }

        SubscriptionPlan plan = requirePlan(tx.getPlanId());
        String cycle = normalizeCycle(tx.getBillingCycle());
        Instant now = Instant.now();
        Instant periodStart = now;
        Instant periodEnd = defaultPeriodEnd(now, cycle);
        Instant nextBilling = periodEnd;

        UserSubscription previous = subscriptionRepo.findByUserId(tx.getUserId()).orElse(null);
        String oldRzpSubId = previous != null ? previous.getRazorpaySubscriptionId() : null;
        String changeAction = "ACTIVE";
        if (previous != null && previous.isCurrentlyEntitled(now)
                && (!Objects.equals(previous.getPlanId(), plan.getId()) || !Objects.equals(previous.getBillingCycle(), cycle))) {
            int oldPrice = parseInr(previous.getPrice());
            int newPrice = resolvePlanPriceInr(plan, cycle);
            changeAction = newPrice >= oldPrice ? "UPGRADED" : "DOWNGRADED";
            if (oldRzpSubId != null
                    && !oldRzpSubId.isBlank()
                    && !oldRzpSubId.equals(tx.getRazorpaySubscriptionId())
                    && properties.isConfigured()) {
                try {
                    gatewayClient.cancelSubscription(oldRzpSubId, false);
                } catch (Exception ignored) {
                    // Best-effort cancellation of superseded subscription
                }
            }
        }

        if (tx.getRazorpaySubscriptionId() != null && !tx.getRazorpaySubscriptionId().isBlank()) {
            RazorpaySubscriptionData remoteSub = preloadedSub;
            if (remoteSub == null && properties.isConfigured()) {
                try {
                    remoteSub = gatewayClient.fetchSubscription(tx.getRazorpaySubscriptionId());
                } catch (Exception ignored) {
                    remoteSub = null;
                }
            }
            if (remoteSub != null) {
                periodStart = epochToInstant(remoteSub.currentStartEpochSeconds(), periodStart);
                periodEnd = epochToInstant(remoteSub.currentEndEpochSeconds(), periodEnd);
                nextBilling = epochToInstant(remoteSub.chargeAtEpochSeconds(), periodEnd);
            }
        }

        UserSubscription sub = previous != null ? previous : new UserSubscription();
        sub.setUserId(tx.getUserId());
        sub.setPlanId(plan.getId());
        sub.setPlanName(plan.getName());
        sub.setPrice(tx.getAmount());
        sub.setPeriod(cyclePeriodSuffix(cycle));
        sub.setQuality(plan.getQuality());
        sub.setDevices(plan.getDevices());
        sub.setPaymentMethod(tx.getPaymentMethod());
        sub.setStatus("ACTIVE");
        sub.setBillingCycle(cycle);
        sub.setActive(true);
        sub.setAutoRenew(tx.getRazorpaySubscriptionId() != null && !tx.getRazorpaySubscriptionId().isBlank());
        sub.setCancelAtPeriodEnd(false);
        sub.setCancelledAt(null);
        sub.setGracePeriodEndsAt(null);
        sub.setPendingPlanId(null);
        sub.setPendingBillingCycle(null);
        sub.setCurrentPeriodStart(periodStart);
        sub.setCurrentPeriodEnd(periodEnd);
        sub.setNextBillingAt(sub.isAutoRenew() ? nextBilling : null);
        sub.setExpiresAt(periodEnd.toEpochMilli());
        if (tx.getRazorpaySubscriptionId() != null) {
            sub.setRazorpaySubscriptionId(tx.getRazorpaySubscriptionId());
        }
        sub.setLatestTransactionId(tx.getId());
        sub.setRazorpayMode(tx.getRazorpayMode());
        sub.setUpdatedAt(now);
        subscriptionRepo.save(sub);

        syncUserPlan(tx.getUserId(), plan.getName());
        recordSubscriptionHistory(tx.getUserId(), plan.getId(), plan.getName(), cycle, tx.getAmount(),
                changeAction, sub.getRazorpaySubscriptionId(), periodStart, periodEnd,
                "Payment verified (" + firstNonBlank(tx.getRazorpayPaymentId(), tx.getId()) + ")");
        recordActivity("star", "Payment Received",
                tx.getAmount() + " — " + plan.getName() + " Plan", "text-amber-400");
    }

    private UserSubscription normalizeSubscriptionState(Long userId) {
        UserSubscription sub = subscriptionRepo.findByUserId(userId).orElse(null);
        if (sub == null) return null;

        Instant now = Instant.now();
        String st = sub.getStatus() != null ? sub.getStatus().toUpperCase(Locale.ROOT) : "ACTIVE";
        if (("ACTIVE".equals(st) || "CANCELLED".equals(st) || "COMPLETED".equals(st))
                && sub.isActive()
                && sub.getExpiresAt() != null
                && sub.getExpiresAt() > 0
                && sub.getExpiresAt() <= now.toEpochMilli()) {
            sub.setStatus("EXPIRED");
            sub.setActive(false);
            sub.setAutoRenew(false);
            sub.setNextBillingAt(null);
            sub.setUpdatedAt(now);
            sub = subscriptionRepo.save(sub);
            syncUserPlan(userId, "FREE");
            recordSubscriptionHistory(userId, sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                    sub.getPrice(), "EXPIRED", sub.getRazorpaySubscriptionId(),
                    sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd(), "Subscription period expired");
        } else if (("PAST_DUE".equals(st) || "HALTED".equals(st))
                && (sub.getGracePeriodEndsAt() == null || !sub.getGracePeriodEndsAt().isAfter(now))
                && sub.isActive()) {
            sub.setStatus("EXPIRED");
            sub.setActive(false);
            sub.setAutoRenew(false);
            sub.setNextBillingAt(null);
            sub.setUpdatedAt(now);
            sub = subscriptionRepo.save(sub);
            syncUserPlan(userId, "FREE");
            recordSubscriptionHistory(userId, sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                    sub.getPrice(), "EXPIRED", sub.getRazorpaySubscriptionId(),
                    sub.getCurrentPeriodStart(), sub.getGracePeriodEndsAt(), "Grace period ended after failed renewal");
        }
        return sub;
    }

    private void applyGracePeriod(UserSubscription sub, String newStatus, String note) {
        Instant now = Instant.now();
        int graceHours = properties.getGracePeriodHours();
        Instant graceEnd = graceHours > 0 ? now.plus(graceHours, ChronoUnit.HOURS) : now;
        boolean stillInGrace = graceHours > 0;

        sub.setStatus(newStatus);
        sub.setGracePeriodEndsAt(graceEnd);
        sub.setActive(stillInGrace);
        sub.setUpdatedAt(now);
        subscriptionRepo.save(sub);

        if (!stillInGrace) {
            syncUserPlan(sub.getUserId(), "FREE");
        }
        recordSubscriptionHistory(sub.getUserId(), sub.getPlanId(), sub.getPlanName(), sub.getBillingCycle(),
                sub.getPrice(), newStatus, sub.getRazorpaySubscriptionId(),
                sub.getCurrentPeriodStart(), graceEnd, note);
    }

    private UserSubscription resolveOrAttachSubscriptionFromWebhook(String rzpSubId, Map<String, Object> subEntity) {
        Optional<UserSubscription> byRzp = subscriptionRepo.findByRazorpaySubscriptionId(rzpSubId);
        if (byRzp.isPresent()) return byRzp.get();

        Map<String, Object> notes = mapVal(subEntity.get("notes"));
        String userIdStr = str(notes.get("userId"));
        String planId = str(notes.get("planId"));
        String cycle = normalizeCycle(str(notes.get("billingCycle")));
        if (userIdStr == null || planId == null) return null;

        Long userId = Long.parseLong(userIdStr);
        SubscriptionPlan plan = planRepo.findById(planId).orElse(null);
        if (plan == null) return null;

        int amountInr = resolvePlanPriceInr(plan, cycle);
        UserSubscription sub = subscriptionRepo.findByUserId(userId).orElseGet(UserSubscription::new);
        sub.setUserId(userId);
        sub.setPlanId(plan.getId());
        sub.setPlanName(plan.getName());
        sub.setPrice("₹" + amountInr);
        sub.setPeriod(cyclePeriodSuffix(cycle));
        sub.setQuality(plan.getQuality());
        sub.setDevices(plan.getDevices());
        sub.setBillingCycle(cycle);
        sub.setRazorpaySubscriptionId(rzpSubId);
        sub.setRazorpayPlanId(str(subEntity.get("plan_id")));
        sub.setRazorpayMode(properties.resolveMode());
        return sub;
    }

    private PaymentTransaction resolveTransactionForPayment(Map<String, Object> paymentEntity) {
        String paymentId = str(paymentEntity.get("id"));
        if (paymentId != null) {
            Optional<PaymentTransaction> byPay = paymentRepo.findByRazorpayPaymentId(paymentId);
            if (byPay.isPresent()) return byPay.get();
        }
        String orderId = str(paymentEntity.get("order_id"));
        if (orderId != null) {
            Optional<PaymentTransaction> byOrder = paymentRepo.findByRazorpayOrderId(orderId);
            if (byOrder.isPresent()) return byOrder.get();
        }
        String subId = str(paymentEntity.get("subscription_id"));
        if (subId != null) {
            Optional<PaymentTransaction> bySub = paymentRepo.findTopByRazorpaySubscriptionIdOrderByCreatedAtDesc(subId);
            if (bySub.isPresent()) return bySub.get();
        }
        Map<String, Object> notes = mapVal(paymentEntity.get("notes"));
        String txId = str(notes.get("transactionId"));
        if (txId != null) {
            return paymentRepo.findById(txId).orElse(null);
        }
        return null;
    }

    private String getOrCreateRazorpayPlan(SubscriptionPlan plan, String cycle, long amountPaise) {
        String mode = properties.resolveMode();
        Optional<RazorpayPlanMapping> existing = planMappingRepo
                .findByPlanIdAndBillingCycleAndRazorpayModeAndAmountPaise(plan.getId(), cycle, mode, amountPaise);
        if (existing.isPresent()) {
            return existing.get().getRazorpayPlanId();
        }

        String lockKey = plan.getId() + "|" + cycle + "|" + mode + "|" + amountPaise;
        Object lock = planCreationLocks.computeIfAbsent(lockKey, k -> new Object());
        synchronized (lock) {
            Optional<RazorpayPlanMapping> rechecked = planMappingRepo
                    .findByPlanIdAndBillingCycleAndRazorpayModeAndAmountPaise(plan.getId(), cycle, mode, amountPaise);
            if (rechecked.isPresent()) {
                return rechecked.get().getRazorpayPlanId();
            }

            String rzpPeriod = "YEARLY".equals(cycle) ? "yearly" : "monthly";
            int rzpInterval = "QUARTERLY".equals(cycle) ? 3 : 1;
            String display = plan.getName() + " (" + cycleLabel(cycle) + ")";
            RazorpayPlanData created = gatewayClient.createPlan(
                    rzpPeriod, rzpInterval, display,
                    plan.getQuality() + " · " + plan.getDevices(),
                    amountPaise, properties.getCurrency());

            RazorpayPlanMapping mapping = new RazorpayPlanMapping();
            mapping.setPlanId(plan.getId());
            mapping.setBillingCycle(cycle);
            mapping.setRazorpayMode(mode);
            mapping.setAmountPaise(amountPaise);
            mapping.setRazorpayPlanId(created.id());
            try {
                requiresNewTx.executeWithoutResult(status -> planMappingRepo.saveAndFlush(mapping));
                return created.id();
            } catch (DataIntegrityViolationException concurrent) {
                return planMappingRepo
                        .findByPlanIdAndBillingCycleAndRazorpayModeAndAmountPaise(plan.getId(), cycle, mode, amountPaise)
                        .map(RazorpayPlanMapping::getRazorpayPlanId)
                        .orElse(created.id());
            }
        }
    }

    private void revokePurchaseForTransaction(String transactionId) {
        purchaseRepo.findByPaymentTransactionId(transactionId).ifPresent(p -> {
            p.setActive(false);
            purchaseRepo.save(p);
        });
    }

    private boolean isOutOfOrderStaleEvent(UserSubscription sub, Long eventCreatedAtEpoch) {
        return eventCreatedAtEpoch != null && sub.getLastWebhookEpoch() != null
                && eventCreatedAtEpoch < sub.getLastWebhookEpoch();
    }

    private void updateWebhookEpoch(UserSubscription sub, Long eventCreatedAtEpoch) {
        if (eventCreatedAtEpoch != null
                && (sub.getLastWebhookEpoch() == null || eventCreatedAtEpoch > sub.getLastWebhookEpoch())) {
            sub.setLastWebhookEpoch(eventCreatedAtEpoch);
        }
    }

    private boolean isSettledStatus(String status) {
        return STATUS_CAPTURED.equalsIgnoreCase(status)
                || STATUS_PARTIALLY_REFUNDED.equalsIgnoreCase(status)
                || STATUS_REFUNDED.equalsIgnoreCase(status);
    }

    private boolean isReconcilableStatus(String status) {
        return STATUS_CREATED.equalsIgnoreCase(status)
                || STATUS_PENDING.equalsIgnoreCase(status)
                || STATUS_PROCESSING.equalsIgnoreCase(status)
                || STATUS_AUTHORIZED.equalsIgnoreCase(status);
    }

    private PaymentVerificationResponse buildVerificationResponse(PaymentTransaction tx, boolean verified, String message) {
        ActiveSubscriptionResponse subDto = null;
        if ("SUBSCRIPTION".equals(tx.getPaymentType()) && tx.getUserId() != null) {
            UserSubscription sub = normalizeSubscriptionState(tx.getUserId());
            if (sub != null) {
                SubscriptionPlan plan = planRepo.findById(sub.getPlanId()).orElse(null);
                subDto = DtoMapper.toSubscriptionSnapshotResponse(sub, plan, sub.isCurrentlyEntitled(Instant.now()));
            }
        }
        MediaPurchaseResponse purchaseDto = null;
        if (tx.getMediaId() != null) {
            Instant now = Instant.now();
            purchaseDto = purchaseRepo.findByPaymentTransactionId(tx.getId())
                    .map(p -> {
                        String title = mediaRepo.findById(p.getMediaId()).map(MediaItem::getTitle).orElse(p.getMediaId());
                        return new MediaPurchaseResponse(
                                p.getId(), p.getMediaId(), title, p.getPurchaseType(),
                                tx.getAmount(), p.getPurchasedAt(), p.getExpiresAt(), p.isCurrentlyEntitled(now));
                    })
                    .orElse(null);
        }
        boolean entitlementActive = (subDto != null && subDto.active()) || (purchaseDto != null && purchaseDto.active());
        return new PaymentVerificationResponse(
                tx.getId(), tx.getStatus(), verified, entitlementActive, message,
                tx.getPaymentMethod(), tx.getRazorpayPaymentId(), tx.getRazorpayOrderId(),
                tx.getRazorpaySubscriptionId(), subDto, purchaseDto
        );
    }

    private PaymentHistoryItemResponse toPaymentHistoryItem(PaymentTransaction tx) {
        return new PaymentHistoryItemResponse(
                tx.getId(), tx.getPaymentType(), tx.getPlan(), tx.getPlanId(),
                tx.getMediaId(), tx.getBillingCycle(), tx.getAmount(),
                tx.getAmountValue(), tx.getAmountPaise(), tx.getRefundedAmountPaise(), tx.getCurrency(),
                tx.getPaymentMethod(), tx.getDate(), tx.getStatus(),
                tx.getRazorpayOrderId(), tx.getRazorpaySubscriptionId(), tx.getRazorpayPaymentId(),
                tx.getFailureReason(), tx.getRefundId(), tx.getRazorpayMode(), tx.getCreatedAt(), tx.getVerifiedAt()
        );
    }

    private RefundRecordResponse toRefundResponse(RefundRecord r) {
        return new RefundRecordResponse(
                r.getId(), r.getPaymentTransactionId(), r.getRazorpayPaymentId(), r.getRazorpayRefundId(),
                r.getAmountPaise(), "₹" + (r.getAmountPaise() / 100), r.getCurrency(),
                r.getRefundType(), r.getStatus(), r.getReason(), r.getFailureReason(),
                r.getRazorpayMode(), r.getCreatedAt(), r.getProcessedAt()
        );
    }

    private PaymentTransaction buildTransaction(
            String txId, UserAccount user, String paymentType, String cycle,
            String planId, String mediaId, String label, int amountInr, long amountPaise) {
        PaymentTransaction tx = new PaymentTransaction();
        tx.setId(txId);
        tx.setUserId(user.getId());
        tx.setCustomer(user.getName());
        tx.setPlan(label);
        tx.setPlanId(planId);
        tx.setMediaId(mediaId);
        tx.setPaymentType(paymentType);
        tx.setBillingCycle(cycle);
        tx.setAmount("₹" + amountInr);
        tx.setAmountValue(amountInr);
        tx.setAmountPaise(amountPaise);
        tx.setCurrency(properties.getCurrency());
        tx.setPaymentMethod("Razorpay");
        tx.setDate(LocalDate.now(ZoneOffset.UTC).format(TX_DATE_FMT));
        tx.setStatus(STATUS_CREATED);
        tx.setRazorpayMode(properties.resolveMode());
        tx.setUpdatedAt(Instant.now());
        return tx;
    }

    private void syncUserPlan(Long userId, String planName) {
        userRepo.findById(userId).ifPresent(user -> {
            user.setPlan(planName);
            userRepo.save(user);
        });
    }

    private void recordSubscriptionHistory(
            Long userId, String planId, String planName, String cycle, String amount,
            String status, String rzpSubId, Instant periodStart, Instant periodEnd, String note) {
        SubscriptionHistory h = new SubscriptionHistory();
        h.setUserId(userId);
        h.setPlanId(planId);
        h.setPlanName(planName);
        h.setBillingCycle(cycle);
        h.setAmount(amount);
        h.setStatus(status);
        h.setRazorpaySubscriptionId(rzpSubId);
        h.setPeriodStart(periodStart);
        h.setPeriodEnd(periodEnd);
        h.setNote(note);
        subHistoryRepo.save(h);
    }

    private void recordActivity(String icon, String label, String sub, String color) {
        ActivityLog logEntry = new ActivityLog();
        logEntry.setIcon(icon);
        logEntry.setLabel(label);
        logEntry.setSub(sub);
        logEntry.setTimeLabel("Just now");
        logEntry.setColor(color);
        activityRepo.save(logEntry);
    }

    private void ensureGatewayReady() {
        if (!properties.isConfigured()) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Razorpay payment gateway is not configured. Please set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.");
        }
    }

    private UserAccount requireUser(Long userId) {
        return userRepo.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private SubscriptionPlan requirePlan(String planId) {
        if (planId == null || planId.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "planId is required");
        }
        return planRepo.findById(planId.trim().toLowerCase(Locale.ROOT))
                .filter(SubscriptionPlan::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subscription plan not found"));
    }

    private int resolvePlanPriceInr(SubscriptionPlan plan, String cycle) {
        Integer val = switch (cycle) {
            case "QUARTERLY" -> plan.getQuarterlyPriceAmount();
            case "YEARLY" -> plan.getYearlyPriceAmount();
            default -> plan.getPriceAmount();
        };
        if (val == null || val <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Billing cycle '" + cycle + "' is not configured for plan '" + plan.getName() + "'");
        }
        return val;
    }

    private String normalizeCycle(String raw) {
        if (raw == null || raw.isBlank()) return "MONTHLY";
        String up = raw.trim().toUpperCase(Locale.ROOT);
        return switch (up) {
            case "MONTHLY", "QUARTERLY", "YEARLY" -> up;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported billing cycle: " + raw);
        };
    }

    private String normalizeOrderType(String raw) {
        String up = raw != null ? raw.trim().toUpperCase(Locale.ROOT) : "";
        return switch (up) {
            case "MOVIE_PURCHASE", "BUY" -> "MOVIE_PURCHASE";
            case "MOVIE_RENTAL", "RENT" -> "MOVIE_RENTAL";
            case "SUBSCRIPTION_ONE_TIME" -> "SUBSCRIPTION_ONE_TIME";
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported order type: " + raw);
        };
    }

    private String normalizeIdempotencyKey(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        return trimmed.length() > 100 ? trimmed.substring(0, 100) : trimmed;
    }

    private int defaultTotalCountForCycle(String cycle) {
        return switch (cycle) {
            case "YEARLY" -> 10;
            case "QUARTERLY" -> 40;
            default -> 120;
        };
    }

    private String cyclePeriodSuffix(String cycle) {
        return switch (cycle) {
            case "QUARTERLY" -> "/quarter";
            case "YEARLY" -> "/year";
            default -> "/month";
        };
    }

    private String cycleLabel(String cycle) {
        return switch (cycle) {
            case "QUARTERLY" -> "Quarterly";
            case "YEARLY" -> "Yearly";
            default -> "Monthly";
        };
    }

    private Instant defaultPeriodEnd(Instant start, String cycle) {
        return switch (cycle) {
            case "QUARTERLY" -> start.plus(90, ChronoUnit.DAYS);
            case "YEARLY" -> start.plus(365, ChronoUnit.DAYS);
            default -> start.plus(30, ChronoUnit.DAYS);
        };
    }

    private String mapRazorpayPaymentStatus(RazorpayPaymentData payment) {
        if (payment.captured() || "captured".equalsIgnoreCase(payment.status())) {
            return STATUS_CAPTURED;
        }
        String st = payment.status() != null ? payment.status().toLowerCase(Locale.ROOT) : "";
        return switch (st) {
            case "authorized" -> STATUS_AUTHORIZED;
            case "failed" -> STATUS_FAILED;
            case "refunded" -> STATUS_REFUNDED;
            default -> STATUS_PENDING;
        };
    }

    private String normalizeRefundStatus(String status) {
        if (status == null || status.isBlank()) return "PENDING";
        return switch (status.trim().toLowerCase(Locale.ROOT)) {
            case "processed" -> "PROCESSED";
            case "failed" -> "FAILED";
            default -> "PENDING";
        };
    }

    private String formatMethod(String method) {
        if (method == null || method.isBlank()) return "Razorpay";
        return switch (method.trim().toLowerCase(Locale.ROOT)) {
            case "upi" -> "UPI";
            case "card" -> "Card";
            case "netbanking" -> "Netbanking";
            case "wallet" -> "Wallet";
            case "emandate" -> "eMandate";
            default -> method.trim();
        };
    }

    private String deriveWebhookEventId(
            String eventIdHeader, String eventType, Object createdAtObj,
            String paymentId, String orderId, String subscriptionId, String payloadHash) {
        if (eventIdHeader != null && !eventIdHeader.isBlank()) {
            return eventIdHeader.trim();
        }
        String entityKey = firstNonBlank(paymentId, subscriptionId, orderId, "none");
        String ts = createdAtObj != null ? String.valueOf(createdAtObj) : "0";
        return eventType + ":" + entityKey + ":" + ts + ":" + payloadHash.substring(0, 12);
    }

    private String newTransactionId() {
        return "TX-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
    }

    private String newRefundId() {
        return "RF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
    }

    private Instant epochToInstant(Long epochSeconds, Instant fallback) {
        return (epochSeconds != null && epochSeconds > 0) ? Instant.ofEpochSecond(epochSeconds) : fallback;
    }

    private int parseInr(String priceStr) {
        if (priceStr == null) return 0;
        String digits = priceStr.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? 0 : Integer.parseInt(digits);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapVal(Object val) {
        return val instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    private String str(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val);
        return s.isBlank() ? null : s;
    }

    private Long nullableLong(Object val) {
        return val instanceof Number n ? n.longValue() : null;
    }

    private Long firstNonNullLong(Long... values) {
        for (Long v : values) {
            if (v != null) return v;
        }
        return null;
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    private String truncate(String val, int maxLen) {
        if (val == null) return null;
        return val.length() <= maxLen ? val : val.substring(0, maxLen);
    }
}
