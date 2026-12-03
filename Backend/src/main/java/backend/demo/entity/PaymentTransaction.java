package backend.demo.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "payment_transactions",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_payment_tx_user_idemp", columnNames = {"user_id", "idempotency_key"})
    },
    indexes = {
        @Index(name = "idx_payment_tx_status_created", columnList = "status, created_at")
    }
)
public class PaymentTransaction {

    @Id
    @Column(length = 40)
    private String id;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, length = 100)
    private String customer;

    @Column(nullable = false, length = 60)
    private String plan;

    @Column(nullable = false, length = 30)
    private String amount;

    @Column(nullable = false)
    private int amountValue;

    @Column(nullable = false, length = 30)
    private String paymentMethod = "UPI";

    @Column(name = "tx_date", nullable = false, length = 40)
    private String date;

    @Column(nullable = false, length = 30)
    private String status = "Paid";

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false, length = 30, columnDefinition = "varchar(30) default 'SUBSCRIPTION'")
    private String paymentType = "SUBSCRIPTION";

    @Column(length = 20)
    private String billingCycle = "MONTHLY";

    @Column(length = 40)
    private String planId;

    @Column(length = 80)
    private String mediaId;

    @Column(nullable = false, length = 10, columnDefinition = "varchar(10) default 'INR'")
    private String currency = "INR";

    @Column(nullable = false, columnDefinition = "bigint default 0")
    private long amountPaise = 0L;

    @Column(unique = true, length = 80)
    private String razorpayOrderId;

    @Column(length = 80)
    private String razorpaySubscriptionId;

    @Column(unique = true, length = 80)
    private String razorpayPaymentId;

    @Column(length = 80)
    private String razorpayInvoiceId;

    @Column(length = 200)
    private String razorpaySignature;

    @Column(length = 20)
    private String razorpayMode;

    @Column(length = 500)
    private String failureReason;

    @Column(length = 80)
    private String refundId;

    @Column
    private Instant refundedAt;

    @Column
    private Instant verifiedAt;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "refunded_amount_paise", nullable = false, columnDefinition = "bigint default 0")
    private long refundedAmountPaise = 0L;

    @Column
    private Instant updatedAt = Instant.now();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getCustomer() {
        return customer;
    }

    public void setCustomer(String customer) {
        this.customer = customer;
    }

    public String getPlan() {
        return plan;
    }

    public void setPlan(String plan) {
        this.plan = plan;
    }

    public String getAmount() {
        return amount;
    }

    public void setAmount(String amount) {
        this.amount = amount;
    }

    public int getAmountValue() {
        return amountValue;
    }

    public void setAmountValue(int amountValue) {
        this.amountValue = amountValue;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getPaymentType() {
        return paymentType;
    }

    public void setPaymentType(String paymentType) {
        this.paymentType = paymentType;
    }

    public String getBillingCycle() {
        return billingCycle;
    }

    public void setBillingCycle(String billingCycle) {
        this.billingCycle = billingCycle;
    }

    public String getPlanId() {
        return planId;
    }

    public void setPlanId(String planId) {
        this.planId = planId;
    }

    public String getMediaId() {
        return mediaId;
    }

    public void setMediaId(String mediaId) {
        this.mediaId = mediaId;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public void setAmountPaise(long amountPaise) {
        this.amountPaise = amountPaise;
    }

    public String getRazorpayOrderId() {
        return razorpayOrderId;
    }

    public void setRazorpayOrderId(String razorpayOrderId) {
        this.razorpayOrderId = razorpayOrderId;
    }

    public String getRazorpaySubscriptionId() {
        return razorpaySubscriptionId;
    }

    public void setRazorpaySubscriptionId(String razorpaySubscriptionId) {
        this.razorpaySubscriptionId = razorpaySubscriptionId;
    }

    public String getRazorpayPaymentId() {
        return razorpayPaymentId;
    }

    public void setRazorpayPaymentId(String razorpayPaymentId) {
        this.razorpayPaymentId = razorpayPaymentId;
    }

    public String getRazorpayInvoiceId() {
        return razorpayInvoiceId;
    }

    public void setRazorpayInvoiceId(String razorpayInvoiceId) {
        this.razorpayInvoiceId = razorpayInvoiceId;
    }

    public String getRazorpaySignature() {
        return razorpaySignature;
    }

    public void setRazorpaySignature(String razorpaySignature) {
        this.razorpaySignature = razorpaySignature;
    }

    public String getRazorpayMode() {
        return razorpayMode;
    }

    public void setRazorpayMode(String razorpayMode) {
        this.razorpayMode = razorpayMode;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public String getRefundId() {
        return refundId;
    }

    public void setRefundId(String refundId) {
        this.refundId = refundId;
    }

    public Instant getRefundedAt() {
        return refundedAt;
    }

    public void setRefundedAt(Instant refundedAt) {
        this.refundedAt = refundedAt;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(Instant verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public long getRefundedAmountPaise() {
        return refundedAmountPaise;
    }

    public void setRefundedAmountPaise(long refundedAmountPaise) {
        this.refundedAmountPaise = refundedAmountPaise;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
