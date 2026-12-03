package backend.demo.service;

import backend.demo.config.RazorpayProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

@Service
public class RazorpaySignatureService {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private final RazorpayProperties properties;

    public RazorpaySignatureService(RazorpayProperties properties) {
        this.properties = properties;
    }

    public boolean verifyOrderPaymentSignature(String razorpayOrderId, String razorpayPaymentId, String signature) {
        if (isBlank(razorpayOrderId) || isBlank(razorpayPaymentId) || isBlank(signature) || !properties.isConfigured()) {
            return false;
        }
        String payload = razorpayOrderId.trim() + "|" + razorpayPaymentId.trim();
        return matchesHmac(payload, properties.getKeySecret(), signature);
    }

    public boolean verifySubscriptionPaymentSignature(String razorpayPaymentId, String razorpaySubscriptionId, String signature) {
        if (isBlank(razorpayPaymentId) || isBlank(razorpaySubscriptionId) || isBlank(signature) || !properties.isConfigured()) {
            return false;
        }
        String payload = razorpayPaymentId.trim() + "|" + razorpaySubscriptionId.trim();
        return matchesHmac(payload, properties.getKeySecret(), signature);
    }

    public boolean verifyWebhookSignature(String rawBody, String signature) {
        if (rawBody == null || isBlank(signature) || !properties.isWebhookConfigured()) {
            return false;
        }
        return matchesHmac(rawBody, properties.getWebhookSecret(), signature);
    }

    public String hmacSha256Hex(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            SecretKeySpec keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
            mac.init(keySpec);
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to compute HMAC-SHA256 signature", ex);
        }
    }

    public String sha256Hex(String rawBody) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((rawBody != null ? rawBody : "").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to compute SHA-256 hash", ex);
        }
    }

    private boolean matchesHmac(String payload, String secret, String suppliedSignature) {
        String expected = hmacSha256Hex(payload, secret);
        byte[] a = expected.getBytes(StandardCharsets.UTF_8);
        byte[] b = suppliedSignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }

    private boolean isBlank(String val) {
        return val == null || val.isBlank();
    }
}
