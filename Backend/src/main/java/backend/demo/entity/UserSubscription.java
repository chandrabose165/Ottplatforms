package backend.demo.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "user_subscriptions")
public class UserSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(nullable = false, length = 40)
    private String planId;

    @Column(nullable = false, length = 60)
    private String planName;

    @Column(nullable = false, length = 30)
    private String price;

    @Column(nullable = false, length = 30)
    private String period;

    @Column(nullable = false, length = 60)
    private String quality;

    @Column(nullable = false, length = 60)
    private String devices;

    @Column(nullable = false, length = 30)
    private String paymentMethod = "UPI";

    @Column(nullable = false)
    private Long expiresAt;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false, length = 30, columnDefinition = "varchar(30) default 'ACTIVE'")
    private String status = "ACTIVE";

    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) default 'MONTHLY'")
    private String billingCycle = "MONTHLY";

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean autoRenew = true;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean cancelAtPeriodEnd = false;

    @Column
    private Instant cancelledAt;

    @Column
    private Instant currentPeriodStart;

    @Column
    private Instant currentPeriodEnd;

    @Column
    private Instant nextBillingAt;

    @Column
    private Instant gracePeriodEndsAt;

    @Column(unique = true, length = 80)
    private String razorpaySubscriptionId;

    @Column(length = 80)
    private String razorpayPlanId;

    @Column(length = 20)
    private String razorpayMode;

    @Column(length = 40)
    private String pendingPlanId;

    @Column(length = 20)
    private String pendingBillingCycle;

    @Column(name = "latest_transaction_id", length = 40)
    private String latestTransactionId;

    @Column(name = "last_webhook_epoch")
    private Long lastWebhookEpoch;

    @Column
    private Instant updatedAt = Instant.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getPlanId() {
        return planId;
    }

    public void setPlanId(String planId) {
        this.planId = planId;
    }

    public String getPlanName() {
        return planName;
    }

    public void setPlanName(String planName) {
        this.planName = planName;
    }

    public String getPrice() {
        return price;
    }

    public void setPrice(String price) {
        this.price = price;
    }

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public String getQuality() {
        return quality;
    }

    public void setQuality(String quality) {
        this.quality = quality;
    }

    public String getDevices() {
        return devices;
    }

    public void setDevices(String devices) {
        this.devices = devices;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public Long getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Long expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getBillingCycle() {
        return billingCycle;
    }

    public void setBillingCycle(String billingCycle) {
        this.billingCycle = billingCycle;
    }

    public boolean isAutoRenew() {
        return autoRenew;
    }

    public void setAutoRenew(boolean autoRenew) {
        this.autoRenew = autoRenew;
    }

    public boolean isCancelAtPeriodEnd() {
        return cancelAtPeriodEnd;
    }

    public void setCancelAtPeriodEnd(boolean cancelAtPeriodEnd) {
        this.cancelAtPeriodEnd = cancelAtPeriodEnd;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(Instant cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public Instant getCurrentPeriodStart() {
        return currentPeriodStart;
    }

    public void setCurrentPeriodStart(Instant currentPeriodStart) {
        this.currentPeriodStart = currentPeriodStart;
    }

    public Instant getCurrentPeriodEnd() {
        return currentPeriodEnd;
    }

    public void setCurrentPeriodEnd(Instant currentPeriodEnd) {
        this.currentPeriodEnd = currentPeriodEnd;
    }

    public Instant getNextBillingAt() {
        return nextBillingAt;
    }

    public void setNextBillingAt(Instant nextBillingAt) {
        this.nextBillingAt = nextBillingAt;
    }

    public Instant getGracePeriodEndsAt() {
        return gracePeriodEndsAt;
    }

    public void setGracePeriodEndsAt(Instant gracePeriodEndsAt) {
        this.gracePeriodEndsAt = gracePeriodEndsAt;
    }

    public String getRazorpaySubscriptionId() {
        return razorpaySubscriptionId;
    }

    public void setRazorpaySubscriptionId(String razorpaySubscriptionId) {
        this.razorpaySubscriptionId = razorpaySubscriptionId;
    }

    public String getRazorpayPlanId() {
        return razorpayPlanId;
    }

    public void setRazorpayPlanId(String razorpayPlanId) {
        this.razorpayPlanId = razorpayPlanId;
    }

    public String getRazorpayMode() {
        return razorpayMode;
    }

    public void setRazorpayMode(String razorpayMode) {
        this.razorpayMode = razorpayMode;
    }

    public String getPendingPlanId() {
        return pendingPlanId;
    }

    public void setPendingPlanId(String pendingPlanId) {
        this.pendingPlanId = pendingPlanId;
    }

    public String getPendingBillingCycle() {
        return pendingBillingCycle;
    }

    public void setPendingBillingCycle(String pendingBillingCycle) {
        this.pendingBillingCycle = pendingBillingCycle;
    }

    public String getLatestTransactionId() {
        return latestTransactionId;
    }

    public void setLatestTransactionId(String latestTransactionId) {
        this.latestTransactionId = latestTransactionId;
    }

    public Long getLastWebhookEpoch() {
        return lastWebhookEpoch;
    }

    public void setLastWebhookEpoch(Long lastWebhookEpoch) {
        this.lastWebhookEpoch = lastWebhookEpoch;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean isCurrentlyEntitled(Instant now) {
        long nowMs = now.toEpochMilli();
        String st = status != null ? status.toUpperCase() : "";
        if ("ACTIVE".equals(st)) {
            return expiresAt != null && expiresAt > nowMs;
        }
        if ("CANCELLED".equals(st) || "COMPLETED".equals(st)) {
            return active && expiresAt != null && expiresAt > nowMs;
        }
        if ("PAST_DUE".equals(st) || "HALTED".equals(st)) {
            return gracePeriodEndsAt != null && gracePeriodEndsAt.isAfter(now);
        }
        return false;
    }
}
