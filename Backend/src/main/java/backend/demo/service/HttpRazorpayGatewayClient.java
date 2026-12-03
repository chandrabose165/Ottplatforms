package backend.demo.service;

import backend.demo.config.RazorpayProperties;
import backend.demo.exception.ApiException;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class HttpRazorpayGatewayClient implements RazorpayGatewayClient {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final RazorpayProperties properties;
    private final ObjectMapper objectMapper;
    private volatile HttpClient httpClient;

    public HttpRazorpayGatewayClient(RazorpayProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    private HttpClient client() {
        HttpClient local = this.httpClient;
        if (local == null) {
            synchronized (this) {
                local = this.httpClient;
                if (local == null) {
                    local = HttpClient.newBuilder()
                            .connectTimeout(Duration.ofSeconds(10))
                            .build();
                    this.httpClient = local;
                }
            }
        }
        return local;
    }

    @Override
    public RazorpayOrderData createOrder(long amountPaise, String currency, String receipt, Map<String, String> notes) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", amountPaise);
        body.put("currency", currency);
        body.put("receipt", receipt);
        if (notes != null && !notes.isEmpty()) {
            body.put("notes", notes);
        }
        Map<String, Object> res = post("/orders", body);
        return toOrderData(res);
    }

    @Override
    public RazorpayPlanData createPlan(
            String period, int interval, String name, String description, long amountPaise, String currency) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", name);
        item.put("amount", amountPaise);
        item.put("currency", currency);
        if (description != null && !description.isBlank()) {
            item.put("description", description);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("period", period);
        body.put("interval", interval);
        body.put("item", item);
        Map<String, Object> res = post("/plans", body);
        @SuppressWarnings("unchecked")
        Map<String, Object> resItem = (Map<String, Object>) res.get("item");
        return new RazorpayPlanData(
                str(res.get("id")),
                str(res.get("period")),
                intVal(res.get("interval"), interval),
                resItem != null ? longVal(resItem.get("amount"), amountPaise) : amountPaise,
                resItem != null ? str(resItem.get("currency")) : currency
        );
    }

    @Override
    public RazorpaySubscriptionData createSubscription(String razorpayPlanId, int totalCount, Map<String, String> notes) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("plan_id", razorpayPlanId);
        body.put("total_count", totalCount);
        body.put("customer_notify", 1);
        if (notes != null && !notes.isEmpty()) {
            body.put("notes", notes);
        }
        Map<String, Object> res = post("/subscriptions", body);
        return toSubscriptionData(res);
    }

    @Override
    public RazorpayPaymentData fetchPayment(String razorpayPaymentId) {
        Map<String, Object> res = get("/payments/" + encode(razorpayPaymentId));
        return toPaymentData(res);
    }

    @Override
    public RazorpayOrderData fetchOrder(String razorpayOrderId) {
        Map<String, Object> res = get("/orders/" + encode(razorpayOrderId));
        return toOrderData(res);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<RazorpayPaymentData> fetchOrderPayments(String razorpayOrderId) {
        Map<String, Object> res = get("/orders/" + encode(razorpayOrderId) + "/payments");
        Object itemsObj = res.get("items");
        if (!(itemsObj instanceof List<?> items)) {
            return List.of();
        }
        List<RazorpayPaymentData> out = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof Map<?, ?> rawMap) {
                out.add(toPaymentData((Map<String, Object>) rawMap));
            }
        }
        return out;
    }

    @Override
    public RazorpaySubscriptionData fetchSubscription(String razorpaySubscriptionId) {
        Map<String, Object> res = get("/subscriptions/" + encode(razorpaySubscriptionId));
        return toSubscriptionData(res);
    }

    @Override
    public RazorpaySubscriptionData updateSubscription(
            String razorpaySubscriptionId, String razorpayPlanId, boolean scheduleAtCycleEnd) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("plan_id", razorpayPlanId);
        body.put("schedule_change_at", scheduleAtCycleEnd ? "cycle_end" : "now");
        Map<String, Object> res = sendJson("PATCH", "/subscriptions/" + encode(razorpaySubscriptionId), body);
        return toSubscriptionData(res);
    }

    @Override
    public RazorpaySubscriptionData cancelSubscription(String razorpaySubscriptionId, boolean cancelAtCycleEnd) {
        Map<String, Object> body = Map.of("cancel_at_cycle_end", cancelAtCycleEnd ? 1 : 0);
        Map<String, Object> res = post("/subscriptions/" + encode(razorpaySubscriptionId) + "/cancel", body);
        return toSubscriptionData(res);
    }

    @Override
    public RazorpayRefundData refundPayment(String razorpayPaymentId, Long amountPaise, Map<String, String> notes) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (amountPaise != null && amountPaise > 0) {
            body.put("amount", amountPaise);
        }
        if (notes != null && !notes.isEmpty()) {
            body.put("notes", notes);
        }
        Map<String, Object> res = post("/payments/" + encode(razorpayPaymentId) + "/refund", body);
        return toRefundData(res);
    }

    @Override
    public RazorpayRefundData fetchRefund(String razorpayRefundId) {
        Map<String, Object> res = get("/refunds/" + encode(razorpayRefundId));
        return toRefundData(res);
    }

    private Map<String, Object> get(String path) {
        ensureConfigured();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(properties.getApiBaseUrl() + path))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", basicAuthHeader())
                .header("Accept", "application/json")
                .GET()
                .build();
        return executeWithRetry(req);
    }

    private Map<String, Object> post(String path, Map<String, Object> body) {
        return sendJson("POST", path, body);
    }

    private Map<String, Object> sendJson(String method, String path, Map<String, Object> body) {
        ensureConfigured();
        try {
            String json = objectMapper.writeValueAsString(body);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getApiBaseUrl() + path))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", basicAuthHeader())
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            return executeWithRetry(req);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to communicate with Razorpay API: " + ex.getMessage());
        }
    }

    private Map<String, Object> executeWithRetry(HttpRequest req) {
        int maxAttempts = 1 + properties.getMaxRetries();
        ApiException lastApiEx = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                HttpResponse<String> response = client().send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                Map<String, Object> parsed = response.body() != null && !response.body().isBlank()
                        ? objectMapper.readValue(response.body(), MAP_TYPE)
                        : Map.of();
                int code = response.statusCode();
                if (code >= 200 && code < 300) {
                    return parsed;
                }
                String msg = extractErrorDescription(parsed, code);
                boolean retryable = code == 429 || code >= 500;
                if (!retryable || attempt == maxAttempts) {
                    throw new ApiException(
                            retryable ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY,
                            "Razorpay error: " + msg);
                }
                lastApiEx = new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Razorpay error: " + msg);
            } catch (ApiException ex) {
                throw ex;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Razorpay request interrupted");
            } catch (IOException ex) {
                lastApiEx = new ApiException(HttpStatus.BAD_GATEWAY, "Razorpay network timeout/error: " + ex.getMessage());
                if (attempt == maxAttempts) {
                    throw lastApiEx;
                }
            } catch (Exception ex) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Razorpay request failed: " + ex.getMessage());
            }

            sleepBackoff(attempt);
        }
        throw lastApiEx != null ? lastApiEx : new ApiException(HttpStatus.BAD_GATEWAY, "Razorpay request failed");
    }

    private void sleepBackoff(int attempt) {
        long baseMs = properties.getRetryBackoffMs();
        if (baseMs <= 0) {
            return;
        }
        try {
            Thread.sleep(baseMs * attempt);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private void ensureConfigured() {
        if (!properties.isConfigured()) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Razorpay credentials are not configured. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.");
        }
    }

    private String basicAuthHeader() {
        String raw = properties.getKeyId() + ":" + properties.getKeySecret();
        return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private String extractErrorDescription(Map<String, Object> parsed, int statusCode) {
        Object errObj = parsed.get("error");
        if (errObj instanceof Map<?, ?> errMap) {
            Object desc = errMap.get("description");
            if (desc != null && !String.valueOf(desc).isBlank()) {
                return String.valueOf(desc);
            }
            Object code = errMap.get("code");
            if (code != null) {
                return String.valueOf(code);
            }
        }
        return "HTTP " + statusCode;
    }

    private RazorpayOrderData toOrderData(Map<String, Object> res) {
        return new RazorpayOrderData(
                str(res.get("id")),
                longVal(res.get("amount"), 0L),
                str(res.get("currency")),
                str(res.get("receipt")),
                str(res.get("status"))
        );
    }

    private RazorpaySubscriptionData toSubscriptionData(Map<String, Object> res) {
        return new RazorpaySubscriptionData(
                str(res.get("id")),
                str(res.get("plan_id")),
                str(res.get("status")),
                nullableLong(res.get("current_start")),
                nullableLong(res.get("current_end")),
                nullableLong(res.get("charge_at")),
                nullableLong(res.get("ended_at")),
                str(res.get("short_url"))
        );
    }

    private RazorpayPaymentData toPaymentData(Map<String, Object> res) {
        return new RazorpayPaymentData(
                str(res.get("id")),
                str(res.get("order_id")),
                str(res.get("subscription_id")),
                str(res.get("invoice_id")),
                longVal(res.get("amount"), 0L),
                str(res.get("currency")),
                str(res.get("status")),
                str(res.get("method")),
                str(res.get("error_description")),
                Boolean.TRUE.equals(res.get("captured"))
        );
    }

    private RazorpayRefundData toRefundData(Map<String, Object> res) {
        return new RazorpayRefundData(
                str(res.get("id")),
                str(res.get("payment_id")),
                longVal(res.get("amount"), 0L),
                str(res.get("currency")),
                str(res.get("status"))
        );
    }

    private String encode(String val) {
        return URLEncoder.encode(val != null ? val : "", StandardCharsets.UTF_8);
    }

    private String str(Object val) {
        return val != null ? String.valueOf(val) : null;
    }

    private int intVal(Object val, int fallback) {
        return val instanceof Number n ? n.intValue() : fallback;
    }

    private long longVal(Object val, long fallback) {
        return val instanceof Number n ? n.longValue() : fallback;
    }

    private Long nullableLong(Object val) {
        return val instanceof Number n ? n.longValue() : null;
    }
}
