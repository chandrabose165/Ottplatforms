package backend.demo.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class JwtService {

    private static final String HMAC_ALG = "HmacSHA256";
    private final ObjectMapper objectMapper;
    private final byte[] secretBytes;
    private final long expirationMs;
    private final long rememberExpirationMs;

    public JwtService(
            ObjectMapper objectMapper,
            @Value("${app.jwt.secret:CineflickSuperSecretKeyForJwtSigningMustBeAtLeast32BytesLong2026!}") String secret,
            @Value("${app.jwt.expiration-ms:604800000}") long expirationMs,
            @Value("${app.jwt.remember-expiration-ms:2592000000}") long rememberExpirationMs) {
        this.objectMapper = objectMapper;
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.expirationMs = expirationMs;
        this.rememberExpirationMs = rememberExpirationMs;
    }

    public String generateToken(Long userId, String email, String role, boolean remember) {
        long nowSec = System.currentTimeMillis() / 1000L;
        long ttlMs = remember ? rememberExpirationMs : expirationMs;
        long expSec = nowSec + (ttlMs / 1000L);

        Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", String.valueOf(userId));
        payload.put("email", email);
        payload.put("role", role);
        payload.put("iat", nowSec);
        payload.put("exp", expSec);

        String encodedHeader = base64UrlEncode(objectMapper.writeValueAsBytes(header));
        String encodedPayload = base64UrlEncode(objectMapper.writeValueAsBytes(payload));
        String signingInput = encodedHeader + "." + encodedPayload;
        String signature = sign(signingInput);
        return signingInput + "." + signature;
    }

    public Long extractUserIdIfValid(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return null;

            String expectedSig = sign(parts[0] + "." + parts[1]);
            if (!MessageDigest.isEqual(
                    expectedSig.getBytes(StandardCharsets.UTF_8),
                    parts[2].getBytes(StandardCharsets.UTF_8))) {
                return null;
            }

            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(
                    payloadBytes, new TypeReference<Map<String, Object>>() {});

            Object expObj = claims.get("exp");
            long exp = expObj instanceof Number ? ((Number) expObj).longValue() : 0L;
            if (exp <= System.currentTimeMillis() / 1000L) {
                return null;
            }

            Object subObj = claims.get("sub");
            return subObj != null ? Long.parseLong(subObj.toString()) : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALG));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return base64UrlEncode(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign JWT token", ex);
        }
    }

    private String base64UrlEncode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
