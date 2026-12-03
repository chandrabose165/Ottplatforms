package backend.demo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.razorpay")
public class RazorpayProperties {

    private String keyId = "";
    private String keySecret = "";
    private String webhookSecret = "";
    private String apiBaseUrl = "https://api.razorpay.com/v1";
    private int gracePeriodHours = 72;
    private String brandName = "Cineflick";
    private String currency = "INR";
    private int maxRetries = 2;
    private long retryBackoffMs = 250L;
    private boolean reconciliationEnabled = true;
    private long reconciliationIntervalMs = 60000L;
    private int pendingCheckoutExpiryMinutes = 30;

    public String getKeyId() {
        return keyId != null ? keyId.trim() : "";
    }

    public void setKeyId(String keyId) {
        this.keyId = keyId;
    }

    public String getKeySecret() {
        return keySecret != null ? keySecret.trim() : "";
    }

    public void setKeySecret(String keySecret) {
        this.keySecret = keySecret;
    }

    public String getWebhookSecret() {
        return webhookSecret != null ? webhookSecret.trim() : "";
    }

    public void setWebhookSecret(String webhookSecret) {
        this.webhookSecret = webhookSecret;
    }

    public String getApiBaseUrl() {
        return apiBaseUrl != null && !apiBaseUrl.isBlank()
                ? apiBaseUrl.trim().replaceAll("/+$", "")
                : "https://api.razorpay.com/v1";
    }

    public void setApiBaseUrl(String apiBaseUrl) {
        this.apiBaseUrl = apiBaseUrl;
    }

    public int getGracePeriodHours() {
        return Math.max(0, gracePeriodHours);
    }

    public void setGracePeriodHours(int gracePeriodHours) {
        this.gracePeriodHours = gracePeriodHours;
    }

    public String getBrandName() {
        return brandName != null && !brandName.isBlank() ? brandName.trim() : "Cineflick";
    }

    public void setBrandName(String brandName) {
        this.brandName = brandName;
    }

    public String getCurrency() {
        return currency != null && !currency.isBlank() ? currency.trim().toUpperCase() : "INR";
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public int getMaxRetries() {
        return Math.max(0, Math.min(maxRetries, 5));
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public long getRetryBackoffMs() {
        return Math.max(0L, retryBackoffMs);
    }

    public void setRetryBackoffMs(long retryBackoffMs) {
        this.retryBackoffMs = retryBackoffMs;
    }

    public boolean isReconciliationEnabled() {
        return reconciliationEnabled;
    }

    public void setReconciliationEnabled(boolean reconciliationEnabled) {
        this.reconciliationEnabled = reconciliationEnabled;
    }

    public long getReconciliationIntervalMs() {
        return Math.max(5000L, reconciliationIntervalMs);
    }

    public void setReconciliationIntervalMs(long reconciliationIntervalMs) {
        this.reconciliationIntervalMs = reconciliationIntervalMs;
    }

    public int getPendingCheckoutExpiryMinutes() {
        return Math.max(5, pendingCheckoutExpiryMinutes);
    }

    public void setPendingCheckoutExpiryMinutes(int pendingCheckoutExpiryMinutes) {
        this.pendingCheckoutExpiryMinutes = pendingCheckoutExpiryMinutes;
    }

    public boolean isConfigured() {
        return !getKeyId().isBlank() && !getKeySecret().isBlank();
    }

    public boolean isWebhookConfigured() {
        return !getWebhookSecret().isBlank();
    }

    public String resolveMode() {
        String id = getKeyId();
        if (id.startsWith("rzp_live_")) {
            return "LIVE";
        }
        if (id.startsWith("rzp_test_")) {
            return "TEST";
        }
        return isConfigured() ? "CUSTOM" : "UNCONFIGURED";
    }
}
