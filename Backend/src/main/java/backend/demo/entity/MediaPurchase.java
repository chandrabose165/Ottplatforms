package backend.demo.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "media_purchases",
    indexes = {
        @Index(name = "idx_media_purchase_user_media", columnList = "user_id, media_id")
    }
)
public class MediaPurchase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "media_id", nullable = false, length = 80)
    private String mediaId;

    @Column(nullable = false, length = 20)
    private String purchaseType = "BUY";

    @Column(unique = true, nullable = false, length = 40)
    private String paymentTransactionId;

    @Column(nullable = false)
    private long amountPaise;

    @Column(nullable = false, length = 10)
    private String currency = "INR";

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private Instant purchasedAt = Instant.now();

    @Column
    private Instant expiresAt;

    @Column(length = 20)
    private String razorpayMode;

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

    public String getMediaId() {
        return mediaId;
    }

    public void setMediaId(String mediaId) {
        this.mediaId = mediaId;
    }

    public String getPurchaseType() {
        return purchaseType;
    }

    public void setPurchaseType(String purchaseType) {
        this.purchaseType = purchaseType;
    }

    public String getPaymentTransactionId() {
        return paymentTransactionId;
    }

    public void setPaymentTransactionId(String paymentTransactionId) {
        this.paymentTransactionId = paymentTransactionId;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public void setAmountPaise(long amountPaise) {
        this.amountPaise = amountPaise;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getPurchasedAt() {
        return purchasedAt;
    }

    public void setPurchasedAt(Instant purchasedAt) {
        this.purchasedAt = purchasedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public String getRazorpayMode() {
        return razorpayMode;
    }

    public void setRazorpayMode(String razorpayMode) {
        this.razorpayMode = razorpayMode;
    }

    public boolean isCurrentlyEntitled(Instant now) {
        if (!active) {
            return false;
        }
        return expiresAt == null || expiresAt.isAfter(now);
    }
}
