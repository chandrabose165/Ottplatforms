package backend.demo;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import backend.demo.entity.MediaItem;
import backend.demo.entity.MediaPurchase;
import backend.demo.entity.UserSubscription;
import backend.demo.repository.*;
import backend.demo.service.RazorpayGatewayClient;
import backend.demo.service.RazorpayGatewayClient.*;
import backend.demo.service.RazorpaySignatureService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.razorpay.key-id=rzp_test_cineflick123",
        "app.razorpay.key-secret=rzp_test_secret_987654321",
        "app.razorpay.webhook-secret=rzp_webhook_secret_abcdef",
        "app.razorpay.grace-period-hours=48"
})
class RazorpayPaymentIntegrationTests {

    private static final String KEY_SECRET = "rzp_test_secret_987654321";
    private static final String WEBHOOK_SECRET = "rzp_webhook_secret_abcdef";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RazorpaySignatureService signatureService;

    @Autowired
    private MediaItemRepository mediaRepo;

    @Autowired
    private UserSubscriptionRepository subscriptionRepo;

    @Autowired
    private PaymentTransactionRepository paymentRepo;

    @Autowired
    private MediaPurchaseRepository purchaseRepo;

    @Autowired
    private UserAccountRepository userRepo;

    @MockitoBean
    private RazorpayGatewayClient gatewayClient;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        reset(gatewayClient);
    }

    @Test
    void publicPaymentConfigExposesKeyIdAndTestModeWithoutSecrets() throws Exception {
        mockMvc.perform(get("/api/payments/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.webhookConfigured").value(true))
                .andExpect(jsonPath("$.keyId").value("rzp_test_cineflick123"))
                .andExpect(jsonPath("$.mode").value("TEST"))
                .andExpect(jsonPath("$.keySecret").doesNotExist())
                .andExpect(jsonPath("$.webhookSecret").doesNotExist());
    }

    @Test
    void subscriptionUpiFlowSignatureVerificationAndPlanReuse() throws Exception {
        String token = registerUser("upi_sub");

        when(gatewayClient.createPlan(eq("monthly"), eq(1), anyString(), anyString(), eq(29900L), eq("INR")))
                .thenReturn(new RazorpayPlanData("plan_premium_m1", "monthly", 1, 29900L, "INR"));
        when(gatewayClient.createSubscription(eq("plan_premium_m1"), eq(120), anyMap()))
                .thenReturn(new RazorpaySubscriptionData(
                        "sub_upi_001", "plan_premium_m1", "created",
                        null, null, null, null, "https://rzp.io/i/sub001"))
                .thenReturn(new RazorpaySubscriptionData(
                        "sub_upi_002", "plan_premium_m1", "created",
                        null, null, null, null, "https://rzp.io/i/sub002"));

        // Step 1: Create subscription checkout -> price comes strictly from DB (299 INR = 29900 paise)
        MvcResult checkoutRes = mockMvc.perform(post("/api/payments/subscriptions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planId":"premium","billingCycle":"MONTHLY"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flowType").value("SUBSCRIPTION"))
                .andExpect(jsonPath("$.amountPaise").value(29900))
                .andExpect(jsonPath("$.razorpaySubscriptionId").value("sub_upi_001"))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andReturn();
        Map<String, Object> session = toMap(checkoutRes);
        String txId = (String) session.get("transactionId");

        // Legacy direct activation endpoint must refuse bypass
        mockMvc.perform(post("/api/subscriptions/activate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planId":"premium"}
                                """))
                .andExpect(status().isPaymentRequired());

        // Step 2: Invalid signature is rejected and does NOT activate subscription
        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactionId":"%s",
                                  "razorpaySubscriptionId":"sub_upi_001",
                                  "razorpayPaymentId":"pay_upi_001",
                                  "razorpaySignature":"tampered_signature"
                                }
                                """.formatted(txId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Invalid payment signature")));

        mockMvc.perform(get("/api/subscriptions/current").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Step 3: Valid Razorpay signature + captured UPI payment activates subscription
        long nowSec = Instant.now().getEpochSecond();
        long endSec = nowSec + 30L * 86400L;
        String validSig = signatureService.hmacSha256Hex("pay_upi_001|sub_upi_001", KEY_SECRET);
        when(gatewayClient.fetchPayment("pay_upi_001"))
                .thenReturn(new RazorpayPaymentData(
                        "pay_upi_001", null, "sub_upi_001", "inv_001",
                        29900L, "INR", "captured", "upi", null, true));
        when(gatewayClient.fetchSubscription("sub_upi_001"))
                .thenReturn(new RazorpaySubscriptionData(
                        "sub_upi_001", "plan_premium_m1", "active",
                        nowSec, endSec, endSec, null, null));

        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactionId":"%s",
                                  "razorpaySubscriptionId":"sub_upi_001",
                                  "razorpayPaymentId":"pay_upi_001",
                                  "razorpaySignature":"%s"
                                }
                                """.formatted(txId, validSig)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.entitlementActive").value(true))
                .andExpect(jsonPath("$.status").value("CAPTURED"))
                .andExpect(jsonPath("$.paymentMethod").value("UPI"))
                .andExpect(jsonPath("$.subscription.id").value("premium"))
                .andExpect(jsonPath("$.subscription.status").value("ACTIVE"))
                .andExpect(jsonPath("$.subscription.autoRenew").value(true));

        // Duplicate verify replay is idempotent
        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactionId":"%s",
                                  "razorpaySubscriptionId":"sub_upi_001",
                                  "razorpayPaymentId":"pay_upi_001",
                                  "razorpaySignature":"%s"
                                }
                                """.formatted(txId, validSig)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        // Second checkout for same plan reuses Razorpay plan_premium_m1 (createPlan called only once)
        String token2 = registerUser("upi_sub_2");
        mockMvc.perform(post("/api/payments/subscriptions")
                        .header("Authorization", "Bearer " + token2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planId":"premium","billingCycle":"MONTHLY"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.razorpaySubscriptionId").value("sub_upi_002"));

        verify(gatewayClient, times(1)).createPlan(eq("monthly"), eq(1), anyString(), anyString(), eq(29900L), eq("INR"));
    }

    @Test
    void failedUpiAndFailedCardAndPendingPaymentTransitions() throws Exception {
        String token = registerUser("states_tester");

        // 1. Failed UPI payment
        when(gatewayClient.createPlan(eq("monthly"), eq(1), anyString(), anyString(), eq(14900L), eq("INR")))
                .thenReturn(new RazorpayPlanData("plan_mobile_m1", "monthly", 1, 14900L, "INR"));
        when(gatewayClient.createSubscription(eq("plan_mobile_m1"), eq(120), anyMap()))
                .thenReturn(new RazorpaySubscriptionData("sub_fail_upi", "plan_mobile_m1", "created", null, null, null, null, null))
                .thenReturn(new RazorpaySubscriptionData("sub_card_fail", "plan_mobile_m1", "created", null, null, null, null, null))
                .thenReturn(new RazorpaySubscriptionData("sub_pending", "plan_mobile_m1", "created", null, null, null, null, null));

        String txFailUpi = createSubTx(token, "mobile", "MONTHLY");
        String sigFailUpi = signatureService.hmacSha256Hex("pay_fail_upi|sub_fail_upi", KEY_SECRET);
        when(gatewayClient.fetchPayment("pay_fail_upi"))
                .thenReturn(new RazorpayPaymentData("pay_fail_upi", null, "sub_fail_upi", null, 14900L, "INR", "failed", "upi", "UPI collect expired", false));

        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionId":"%s","razorpaySubscriptionId":"sub_fail_upi","razorpayPaymentId":"pay_fail_upi","razorpaySignature":"%s"}
                                """.formatted(txFailUpi, sigFailUpi)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(false))
                .andExpect(jsonPath("$.entitlementActive").value(false))
                .andExpect(jsonPath("$.status").value("FAILED"));

        // 2. Failed Card payment via /payments/fail
        String txFailCard = createSubTx(token, "mobile", "MONTHLY");
        mockMvc.perform(post("/api/payments/fail")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionId":"%s","razorpayPaymentId":"pay_card_declined","reason":"Card declined by issuer"}
                                """.formatted(txFailCard)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureReason").value("Card declined by issuer"));

        // 3. Pending -> Authorized -> Captured via status polling
        String txPending = createSubTx(token, "mobile", "MONTHLY");
        String sigPending = signatureService.hmacSha256Hex("pay_pend_001|sub_pending", KEY_SECRET);
        when(gatewayClient.fetchPayment("pay_pend_001"))
                .thenReturn(new RazorpayPaymentData("pay_pend_001", null, "sub_pending", null, 14900L, "INR", "authorized", "card", null, false))
                .thenReturn(new RazorpayPaymentData("pay_pend_001", null, "sub_pending", null, 14900L, "INR", "captured", "card", null, true));
        long nowSec = Instant.now().getEpochSecond();
        when(gatewayClient.fetchSubscription("sub_pending"))
                .thenReturn(new RazorpaySubscriptionData("sub_pending", "plan_mobile_m1", "active", nowSec, nowSec + 2592000L, nowSec + 2592000L, null, null));

        // Initial verify sees AUTHORIZED -> does NOT grant access yet
        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionId":"%s","razorpaySubscriptionId":"sub_pending","razorpayPaymentId":"pay_pend_001","razorpaySignature":"%s"}
                                """.formatted(txPending, sigPending)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTHORIZED"))
                .andExpect(jsonPath("$.entitlementActive").value(false));

        // Polling status picks up CAPTURED card payment and activates entitlement
        mockMvc.perform(get("/api/payments/" + txPending + "/status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CAPTURED"))
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.entitlementActive").value(true))
                .andExpect(jsonPath("$.paymentMethod").value("Card"));
    }

    @Test
    void webhookIdempotencyRenewalGracePeriodCancellationAndExpiry() throws Exception {
        String email = "webhook_" + System.currentTimeMillis() + "@example.com";
        String token = registerUserWithEmail("WebhookUser", email);
        Long userId = userRepo.findByEmailIgnoreCase(email).orElseThrow().getId();

        when(gatewayClient.createPlan(eq("yearly"), eq(1), anyString(), anyString(), eq(149900L), eq("INR")))
                .thenReturn(new RazorpayPlanData("plan_prem_yr", "yearly", 1, 149900L, "INR"));
        when(gatewayClient.createSubscription(eq("plan_prem_yr"), eq(10), anyMap()))
                .thenReturn(new RazorpaySubscriptionData("sub_wh_001", "plan_prem_yr", "created", null, null, null, null, null));

        String txId = createSubTx(token, "premium", "YEARLY");
        long nowSec = Instant.now().getEpochSecond();
        long endSec = nowSec + 365L * 86400L;

        // Invalid webhook signature -> 401
        String activatedBody = """
                {
                  "event": "subscription.activated",
                  "created_at": %d,
                  "payload": {
                    "subscription": {
                      "entity": {
                        "id": "sub_wh_001",
                        "plan_id": "plan_prem_yr",
                        "status": "active",
                        "current_start": %d,
                        "current_end": %d,
                        "charge_at": %d
                      }
                    }
                  }
                }
                """.formatted(nowSec, nowSec, endSec, endSec);

        mockMvc.perform(post("/api/webhooks/razorpay")
                        .header("X-Razorpay-Signature", "bad_webhook_sig")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activatedBody))
                .andExpect(status().isUnauthorized());

        // Valid webhook activates subscription even if user closed browser
        String activatedSig = signatureService.hmacSha256Hex(activatedBody, WEBHOOK_SECRET);
        mockMvc.perform(post("/api/webhooks/razorpay")
                        .header("X-Razorpay-Signature", activatedSig)
                        .header("X-Razorpay-Event-Id", "evt_act_001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activatedBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("processed"));

        // Duplicate webhook eventId -> duplicate_ignored
        mockMvc.perform(post("/api/webhooks/razorpay")
                        .header("X-Razorpay-Signature", activatedSig)
                        .header("X-Razorpay-Event-Id", "evt_act_001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activatedBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("duplicate_ignored"));

        mockMvc.perform(get("/api/subscriptions/current").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.billingCycle").value("YEARLY"));

        // Automatic renewal via subscription.charged webhook
        long renewedEnd = endSec + 365L * 86400L;
        String chargedBody = """
                {
                  "event": "subscription.charged",
                  "created_at": %d,
                  "payload": {
                    "subscription": {
                      "entity": {
                        "id": "sub_wh_001",
                        "status": "active",
                        "current_start": %d,
                        "current_end": %d,
                        "charge_at": %d
                      }
                    },
                    "payment": {
                      "entity": {
                        "id": "pay_renew_001",
                        "subscription_id": "sub_wh_001",
                        "invoice_id": "inv_renew_001",
                        "amount": 149900,
                        "currency": "INR",
                        "status": "captured",
                        "method": "card"
                      }
                    }
                  }
                }
                """.formatted(nowSec + 10, endSec, renewedEnd, renewedEnd);
        String chargedSig = signatureService.hmacSha256Hex(chargedBody, WEBHOOK_SECRET);
        mockMvc.perform(post("/api/webhooks/razorpay")
                        .header("X-Razorpay-Signature", chargedSig)
                        .header("X-Razorpay-Event-Id", "evt_chg_001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(chargedBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("processed"));

        // Failed renewal -> subscription.halted triggers configurable grace period
        String haltedBody = """
                {
                  "event": "subscription.halted",
                  "created_at": %d,
                  "payload": {
                    "subscription": {
                      "entity": { "id": "sub_wh_001", "status": "halted" }
                    }
                  }
                }
                """.formatted(nowSec + 20);
        mockMvc.perform(post("/api/webhooks/razorpay")
                        .header("X-Razorpay-Signature", signatureService.hmacSha256Hex(haltedBody, WEBHOOK_SECRET))
                        .header("X-Razorpay-Event-Id", "evt_halt_001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(haltedBody))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/subscriptions/manage").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entitled").value(true))
                .andExpect(jsonPath("$.gracePeriodActive").value(true))
                .andExpect(jsonPath("$.current.status").value("HALTED"));

        // Cancellation at period end respects Razorpay & keeps paid-through access
        when(gatewayClient.cancelSubscription("sub_wh_001", true))
                .thenReturn(new RazorpaySubscriptionData("sub_wh_001", "plan_prem_yr", "cancelled", nowSec, renewedEnd, null, renewedEnd, null));

        mockMvc.perform(post("/api/subscriptions/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cancelAtPeriodEnd": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelAtPeriodEnd").value(true))
                .andExpect(jsonPath("$.autoRenew").value(false))
                .andExpect(jsonPath("$.active").value(true));

        // Subscription expiry revokes entitlement
        UserSubscription storedSub = subscriptionRepo.findByUserId(userId).orElseThrow();
        storedSub.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS).toEpochMilli());
        storedSub.setCurrentPeriodEnd(Instant.now().minus(1, ChronoUnit.HOURS));
        subscriptionRepo.save(storedSub);

        mockMvc.perform(get("/api/subscriptions/current").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/subscriptions/manage").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entitled").value(false))
                .andExpect(jsonPath("$.current.status").value("EXPIRED"));
    }

    @Test
    void premiumContentAccessControlMoviePurchaseRentalAndCrossUserIsolation() throws Exception {
        String userA = registerUser("viewer_a");
        String userB = registerUser("viewer_b");

        // Seed a FREE movie and a PREMIUM movie (with buy=199, rent=99)
        MediaItem freeMovie = new MediaItem();
        freeMovie.setId("free-movie-1");
        freeMovie.setTitle("Open Sky");
        freeMovie.setGenre("Drama");
        freeMovie.setYear(2026);
        freeMovie.setRating("8.1");
        freeMovie.setType("Movie");
        freeMovie.setDuration("110 min");
        freeMovie.setLanguages(List.of("English"));
        freeMovie.setAccessTier("FREE");
        freeMovie.setMasterPlaylistPath("free-movie-1/hls/master.m3u8");
        mediaRepo.save(freeMovie);

        MediaItem premiumMovie = new MediaItem();
        premiumMovie.setId("prem-movie-1");
        premiumMovie.setTitle("Royal Vault");
        premiumMovie.setGenre("Thriller");
        premiumMovie.setYear(2026);
        premiumMovie.setRating("8.9");
        premiumMovie.setType("Movie");
        premiumMovie.setDuration("135 min");
        premiumMovie.setLanguages(List.of("English"));
        premiumMovie.setAccessTier("PREMIUM");
        premiumMovie.setPurchasePrice(199);
        premiumMovie.setRentalPrice(99);
        premiumMovie.setRentalHours(48);
        premiumMovie.setMasterPlaylistPath("prem-movie-1/hls/master.m3u8");
        mediaRepo.save(premiumMovie);

        try {
            // Unauthenticated HLS stream is 401
            mockMvc.perform(get("/api/playback/prem-movie-1/hls/master.m3u8"))
                    .andExpect(status().isUnauthorized());

            // Authenticated user without subscription/purchase is blocked (403) on HLS & downloads, and stream metadata marks requiresPayment=true
            mockMvc.perform(get("/api/playback/prem-movie-1/hls/master.m3u8")
                            .header("Authorization", "Bearer " + userA))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/downloads/prem-movie-1")
                            .header("Authorization", "Bearer " + userA))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/playback/prem-movie-1/stream")
                            .header("Authorization", "Bearer " + userA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessGranted").value(false))
                    .andExpect(jsonPath("$.requiresPayment").value(true))
                    .andExpect(jsonPath("$.masterPlaylistUrl").doesNotExist());

            // FREE movie entitlement check is true
            mockMvc.perform(get("/api/payments/entitlements/free-movie-1")
                            .header("Authorization", "Bearer " + userA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.entitled").value(true));

            // User A rents prem-movie-1 via Orders API (₹99 = 9900 paise)
            when(gatewayClient.createOrder(eq(9900L), eq("INR"), anyString(), anyMap()))
                    .thenReturn(new RazorpayOrderData("order_rent_001", 9900L, "INR", "rcpt", "created"));
            MvcResult orderRes = mockMvc.perform(post("/api/payments/orders")
                            .header("Authorization", "Bearer " + userA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"type":"MOVIE_RENTAL","mediaId":"prem-movie-1"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.amountPaise").value(9900))
                    .andExpect(jsonPath("$.razorpayOrderId").value("order_rent_001"))
                    .andReturn();
            String rentTxId = (String) toMap(orderRes).get("transactionId");

            // User B cannot view or verify User A's transaction (403 Forbidden)
            mockMvc.perform(get("/api/payments/" + rentTxId + "/status")
                            .header("Authorization", "Bearer " + userB))
                    .andExpect(status().isForbidden());

            // Verify User A's rental payment with valid order_id|payment_id signature
            String orderSig = signatureService.hmacSha256Hex("order_rent_001|pay_rent_001", KEY_SECRET);
            when(gatewayClient.fetchPayment("pay_rent_001"))
                    .thenReturn(new RazorpayPaymentData("pay_rent_001", "order_rent_001", null, null, 9900L, "INR", "captured", "upi", null, true));

            mockMvc.perform(post("/api/payments/verify")
                            .header("Authorization", "Bearer " + userA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "transactionId":"%s",
                                      "razorpayOrderId":"order_rent_001",
                                      "razorpayPaymentId":"pay_rent_001",
                                      "razorpaySignature":"%s"
                                    }
                                    """.formatted(rentTxId, orderSig)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.entitlementActive").value(true))
                    .andExpect(jsonPath("$.purchase.purchaseType").value("RENT"));

            // User A now has access; User B is still blocked!
            mockMvc.perform(get("/api/payments/entitlements/prem-movie-1")
                            .header("Authorization", "Bearer " + userA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.entitled").value(true))
                    .andExpect(jsonPath("$.hasValidPurchase").value(true));

            mockMvc.perform(get("/api/payments/entitlements/prem-movie-1")
                            .header("Authorization", "Bearer " + userB))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.entitled").value(false));

            // User B's payment history does NOT include User A's transaction
            mockMvc.perform(get("/api/payments/history").header("Authorization", "Bearer " + userB))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", not(hasItem(rentTxId))));
            mockMvc.perform(get("/api/payments/history").header("Authorization", "Bearer " + userA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", hasItem(rentTxId)));

            // Duplicate rental while active is rejected with 409 Conflict
            mockMvc.perform(post("/api/payments/orders")
                            .header("Authorization", "Bearer " + userA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"type":"MOVIE_RENTAL","mediaId":"prem-movie-1"}
                                    """))
                    .andExpect(status().isConflict());

            // Expired rental revokes access
            MediaPurchase p = purchaseRepo.findByPaymentTransactionId(rentTxId).orElseThrow();
            p.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
            purchaseRepo.save(p);

            mockMvc.perform(get("/api/payments/entitlements/prem-movie-1")
                            .header("Authorization", "Bearer " + userA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.entitled").value(false));
        } finally {
            mediaRepo.deleteById("free-movie-1");
            mediaRepo.deleteById("prem-movie-1");
        }
    }

    @Test
    void concurrentMultiUserPaymentsSucceedWithoutCollisions() throws Exception {
        int threads = 5;
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tokens.add(registerUser("concurrent_" + i));
        }

        when(gatewayClient.createPlan(eq("monthly"), eq(1), anyString(), anyString(), eq(49900L), eq("INR")))
                .thenReturn(new RazorpayPlanData("plan_family_m1", "monthly", 1, 49900L, "INR"));
        AtomicInteger subSeq = new AtomicInteger(1);
        when(gatewayClient.createSubscription(eq("plan_family_m1"), eq(120), anyMap()))
                .thenAnswer(inv -> new RazorpaySubscriptionData(
                        "sub_conc_" + subSeq.getAndIncrement(), "plan_family_m1", "created",
                        null, null, null, null, null));
        when(gatewayClient.fetchPayment(anyString()))
                .thenAnswer(inv -> {
                    String pid = inv.getArgument(0);
                    return new RazorpayPaymentData(pid, null, null, null, 49900L, "INR", "captured", "upi", null, true);
                });
        long nowSec = Instant.now().getEpochSecond();
        when(gatewayClient.fetchSubscription(anyString()))
                .thenAnswer(inv -> new RazorpaySubscriptionData(
                        inv.getArgument(0), "plan_family_m1", "active",
                        nowSec, nowSec + 2592000L, nowSec + 2592000L, null, null));

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            final String userToken = tokens.get(i);
            futures.add(pool.submit(() -> {
                startGate.await(5, TimeUnit.SECONDS);
                MvcResult cRes = mockMvc.perform(post("/api/payments/subscriptions")
                                .header("Authorization", "Bearer " + userToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"planId":"family","billingCycle":"MONTHLY"}
                                        """))
                        .andExpect(status().isOk())
                        .andReturn();
                Map<String, Object> session = toMap(cRes);
                String txId = (String) session.get("transactionId");
                String rzpSubId = (String) session.get("razorpaySubscriptionId");
                String payId = "pay_conc_" + idx + "_" + System.nanoTime();
                String sig = signatureService.hmacSha256Hex(payId + "|" + rzpSubId, KEY_SECRET);

                mockMvc.perform(post("/api/payments/verify")
                                .header("Authorization", "Bearer " + userToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "transactionId":"%s",
                                          "razorpaySubscriptionId":"%s",
                                          "razorpayPaymentId":"%s",
                                          "razorpaySignature":"%s"
                                        }
                                        """.formatted(txId, rzpSubId, payId, sig)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.entitlementActive").value(true));
                return txId;
            }));
        }

        startGate.countDown();
        Set<String> txIds = new HashSet<>();
        for (Future<String> f : futures) {
            txIds.add(f.get(20, TimeUnit.SECONDS));
        }
        pool.shutdown();
        assertEquals(threads, txIds.size());
    }

    @Test
    void idempotencyWrongCurrencyReconciliationPartialFullRefundsAndOutOfOrderWebhooks() throws Exception {
        String adminToken = loginAsAdmin();
        String userToken = registerUser("safeguard_user");

        // 1. Idempotency-Key returns identical order without calling Razorpay twice; mismatch conflicts (409)
        MediaItem movie = new MediaItem();
        movie.setId("safeguard-movie-1");
        movie.setTitle("Safeguard Movie");
        movie.setGenre("Thriller");
        movie.setYear(2026);
        movie.setRating("8.9");
        movie.setType("Movie");
        movie.setDuration("2h 10m");
        movie.setAccessTier("PREMIUM");
        movie.setPurchasePrice(200);
        movie.setRentalPrice(100);
        movie.setRentalHours(48);
        movie.setPublished(true);
        movie.setInCatalog(true);
        mediaRepo.save(movie);

        when(gatewayClient.createOrder(eq(20000L), eq("INR"), anyString(), anyMap()))
                .thenReturn(new RazorpayOrderData("order_idemp_1", 20000L, "INR", "rcpt_1", "created"));

        MvcResult firstOrder = mockMvc.perform(post("/api/payments/orders")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", "idemp-order-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"MOVIE_PURCHASE","mediaId":"safeguard-movie-1"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String txOrderId = (String) toMap(firstOrder).get("transactionId");

        MvcResult replayOrder = mockMvc.perform(post("/api/payments/orders")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", "idemp-order-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"MOVIE_PURCHASE","mediaId":"safeguard-movie-1"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(txOrderId, toMap(replayOrder).get("transactionId"));
        verify(gatewayClient, times(1)).createOrder(eq(20000L), eq("INR"), anyString(), anyMap());

        // Same idempotency key with different order type -> 409 Conflict
        mockMvc.perform(post("/api/payments/orders")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", "idemp-order-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"MOVIE_RENTAL","mediaId":"safeguard-movie-1"}
                                """))
                .andExpect(status().isConflict());

        // 2. Wrong currency during verify -> rejected 400 and marked FAILED
        String usdSig = signatureService.hmacSha256Hex("order_idemp_1|pay_usd_bad", KEY_SECRET);
        when(gatewayClient.fetchPayment("pay_usd_bad"))
                .thenReturn(new RazorpayPaymentData("pay_usd_bad", "order_idemp_1", null, null, 20000L, "USD", "captured", "card", null, true));

        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionId":"%s","razorpayOrderId":"order_idemp_1","razorpayPaymentId":"pay_usd_bad","razorpaySignature":"%s"}
                                """.formatted(txOrderId, usdSig)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("currency mismatch")));

        // 3. Missed callback recovery via Scheduled/Admin Reconciliation using fetchOrderPayments(orderId) without paymentId
        when(gatewayClient.createOrder(eq(10000L), eq("INR"), anyString(), anyMap()))
                .thenReturn(new RazorpayOrderData("order_recon_1", 10000L, "INR", "rcpt_2", "created"));
        MvcResult reconOrder = mockMvc.perform(post("/api/payments/orders")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", "idemp-recon-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"MOVIE_RENTAL","mediaId":"safeguard-movie-1"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String reconTxId = (String) toMap(reconOrder).get("transactionId");

        when(gatewayClient.fetchOrderPayments("order_recon_1"))
                .thenReturn(List.of(new RazorpayPaymentData(
                        "pay_recon_001", "order_recon_1", null, null, 10000L, "INR", "captured", "upi", null, true)));

        mockMvc.perform(post("/api/admin/payments/reconcile")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capturedTransactions", greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/payments/entitlements/safeguard-movie-1")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entitled").value(true));

        // 4. Partial refund -> retains PARTIALLY_REFUNDED; idempotent replay returns same refund; remaining full refund -> REFUNDED & revokes access
        when(gatewayClient.refundPayment(eq("pay_recon_001"), eq(4000L), anyMap()))
                .thenReturn(new RazorpayRefundData("rfnd_part_1", "pay_recon_001", 4000L, "INR", "processed"));
        when(gatewayClient.fetchRefund("rfnd_part_1"))
                .thenReturn(new RazorpayRefundData("rfnd_part_1", "pay_recon_001", 4000L, "INR", "processed"));

        mockMvc.perform(post("/api/admin/payments/" + reconTxId + "/refund")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Idempotency-Key", "rf-idemp-part-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountPaise":4000,"reason":"Partial adjustment"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.razorpayRefundId").value("rfnd_part_1"))
                .andExpect(jsonPath("$.refundType").value("PARTIAL"))
                .andExpect(jsonPath("$.status").value("PROCESSED"));

        // Duplicate partial refund with same idempotency key does not call Razorpay again
        mockMvc.perform(post("/api/admin/payments/" + reconTxId + "/refund")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Idempotency-Key", "rf-idemp-part-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountPaise":4000,"reason":"Partial adjustment"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.razorpayRefundId").value("rfnd_part_1"));
        verify(gatewayClient, times(1)).refundPayment(eq("pay_recon_001"), eq(4000L), anyMap());

        // Over-refund attempt (> remaining 6000 paise) fails cleanly
        mockMvc.perform(post("/api/admin/payments/" + reconTxId + "/refund")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountPaise":7000,"reason":"Over refund"}
                                """))
                .andExpect(status().isBadRequest());

        // Remaining refund (6000 paise) completes full refund and revokes entitlement
        when(gatewayClient.refundPayment(eq("pay_recon_001"), eq(6000L), anyMap()))
                .thenReturn(new RazorpayRefundData("rfnd_full_2", "pay_recon_001", 6000L, "INR", "processed"));
        when(gatewayClient.fetchRefund("rfnd_full_2"))
                .thenReturn(new RazorpayRefundData("rfnd_full_2", "pay_recon_001", 6000L, "INR", "processed"));

        mockMvc.perform(post("/api/admin/payments/" + reconTxId + "/refund")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Remaining balance refund"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"));

        mockMvc.perform(get("/api/payments/" + reconTxId + "/status")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));

        mockMvc.perform(get("/api/payments/entitlements/safeguard-movie-1")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entitled").value(false));

        mockMvc.perform(get("/api/payments/" + reconTxId + "/refunds")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Cross-user access to refund history is forbidden
        String otherUserToken = registerUser("other_snooper");
        mockMvc.perform(get("/api/payments/" + reconTxId + "/refunds")
                        .header("Authorization", "Bearer " + otherUserToken))
                .andExpect(status().isForbidden());

        // 5. subscription.authenticated webhook NEVER grants access; out-of-order subscription.activated after cancelled stays CANCELLED; CYCLE_END downgrade updates Razorpay plan
        when(gatewayClient.createPlan(eq("monthly"), eq(1), anyString(), anyString(), eq(49900L), eq("INR")))
                .thenReturn(new RazorpayPlanData("plan_family_m1", "monthly", 1, 49900L, "INR"));
        when(gatewayClient.createPlan(eq("monthly"), eq(1), anyString(), anyString(), eq(14900L), eq("INR")))
                .thenReturn(new RazorpayPlanData("plan_mobile_m1", "monthly", 1, 14900L, "INR"));
        when(gatewayClient.createSubscription(eq("plan_family_m1"), eq(120), anyMap()))
                .thenReturn(new RazorpaySubscriptionData("sub_auth_only", "plan_family_m1", "created", null, null, null, null, null));

        String subTxId = createSubTx(userToken, "family", "MONTHLY");
        long t0 = Instant.now().getEpochSecond();

        String authWebhook = """
                {
                  "event": "subscription.authenticated",
                  "created_at": %d,
                  "payload": { "subscription": { "entity": { "id": "sub_auth_only", "plan_id": "plan_family_m1", "status": "authenticated" } } }
                }
                """.formatted(t0);
        mockMvc.perform(post("/api/webhooks/razorpay")
                        .header("X-Razorpay-Signature", signatureService.hmacSha256Hex(authWebhook, WEBHOOK_SECRET))
                        .header("X-Razorpay-Event-Id", "evt_auth_only_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authWebhook))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/subscriptions/manage")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entitled").value(false))
                .andExpect(jsonPath("$.current.status").value("AUTHORIZED"));

        // Capture first payment -> activates Family subscription
        String subSig = signatureService.hmacSha256Hex("pay_fam_cap|sub_auth_only", KEY_SECRET);
        when(gatewayClient.fetchPayment("pay_fam_cap"))
                .thenReturn(new RazorpayPaymentData("pay_fam_cap", null, "sub_auth_only", "inv_fam", 49900L, "INR", "captured", "upi", null, true));
        when(gatewayClient.fetchSubscription("sub_auth_only"))
                .thenReturn(new RazorpaySubscriptionData("sub_auth_only", "plan_family_m1", "active", t0, t0 + 2592000L, t0 + 2592000L, null, null));

        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionId":"%s","razorpaySubscriptionId":"sub_auth_only","razorpayPaymentId":"pay_fam_cap","razorpaySignature":"%s"}
                                """.formatted(subTxId, subSig)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entitlementActive").value(true));

        // Schedule downgrade to Mobile at cycle end
        when(gatewayClient.updateSubscription("sub_auth_only", "plan_mobile_m1", true))
                .thenReturn(new RazorpaySubscriptionData("sub_auth_only", "plan_mobile_m1", "active", t0, t0 + 2592000L, t0 + 2592000L, null, null));
        mockMvc.perform(post("/api/subscriptions/change-plan")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planId":"mobile","billingCycle":"MONTHLY","timing":"CYCLE_END"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHANGE_SCHEDULED"))
                .andExpect(jsonPath("$.flowType").value("SCHEDULED"));

        // Cancel subscription via newer webhook, then deliver out-of-order older subscription.activated -> must NOT reactivate
        String cancelWebhook = """
                {
                  "event": "subscription.cancelled",
                  "created_at": %d,
                  "payload": { "subscription": { "entity": { "id": "sub_auth_only", "current_end": %d, "ended_at": %d } } }
                }
                """.formatted(t0 + 100, t0 + 2592000L, t0 + 2592000L);
        mockMvc.perform(post("/api/webhooks/razorpay")
                        .header("X-Razorpay-Signature", signatureService.hmacSha256Hex(cancelWebhook, WEBHOOK_SECRET))
                        .header("X-Razorpay-Event-Id", "evt_cancel_ooo_2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelWebhook))
                .andExpect(status().isOk());

        String staleActivated = """
                {
                  "event": "subscription.activated",
                  "created_at": %d,
                  "payload": { "subscription": { "entity": { "id": "sub_auth_only", "status": "active", "current_start": %d, "current_end": %d } } }
                }
                """.formatted(t0 + 20, t0, t0 + 2592000L);
        mockMvc.perform(post("/api/webhooks/razorpay")
                        .header("X-Razorpay-Signature", signatureService.hmacSha256Hex(staleActivated, WEBHOOK_SECRET))
                        .header("X-Razorpay-Event-Id", "evt_stale_activated_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(staleActivated))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/subscriptions/manage")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current.status").value("CANCELLED"))
                .andExpect(jsonPath("$.current.autoRenew").value(false));

        // Admin webhook audit log contains the processed events
        mockMvc.perform(get("/api/admin/payments/webhooks")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))));
    }

    private String loginAsAdmin() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"cineflix@gmail.com","password":"cineflick123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return (String) toMap(loginRes).get("token");
    }

    private String createSubTx(String token, String planId, String cycle) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/payments/subscriptions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planId":"%s","billingCycle":"%s"}
                                """.formatted(planId, cycle)))
                .andExpect(status().isOk())
                .andReturn();
        return (String) toMap(res).get("transactionId");
    }

    private String registerUser(String prefix) throws Exception {
        return registerUserWithEmail("User " + prefix, prefix + "_" + System.nanoTime() + "@example.com");
    }

    private String registerUserWithEmail(String name, String email) throws Exception {
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "password": "password123",
                                  "confirm": "password123",
                                  "agreed": true
                                }
                                """.formatted(name, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return (String) toMap(regResult).get("token");
    }

    private Map<String, Object> toMap(MvcResult res) throws Exception {
        return objectMapper.readValue(res.getResponse().getContentAsString(), new TypeReference<>() {});
    }
}
