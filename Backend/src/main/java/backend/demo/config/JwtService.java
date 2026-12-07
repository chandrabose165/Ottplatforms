package backend.demo.config;

import backend.demo.entity.RevokedToken;
import backend.demo.repository.RevokedTokenRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.DeserializationException;
import io.jsonwebtoken.io.Deserializer;
import io.jsonwebtoken.io.SerializationException;
import io.jsonwebtoken.io.Serializer;
import io.jsonwebtoken.security.Keys;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final String issuer;
    private final long expirationMs;
    private final long rememberExpirationMs;
    private final RevokedTokenRepository revokedTokenRepo;
    private final Serializer<Map<String, ?>> jsonSerializer;
    private final Deserializer<Map<String, ?>> jsonDeserializer;

    public JwtService(
            ObjectMapper objectMapper,
            RevokedTokenRepository revokedTokenRepo,
            @Value("${app.jwt.secret:CineflickSuperSecretKeyForJwtSigningMustBeAtLeast32BytesLong2026!}") String secret,
            @Value("${app.jwt.issuer:cineflick-api}") String issuer,
            @Value("${app.jwt.expiration-ms:604800000}") long expirationMs,
            @Value("${app.jwt.remember-expiration-ms:2592000000}") long rememberExpirationMs) {
        this.signingKey = Keys.hmacShaKeyFor(deriveMinimum256BitKey(secret));
        this.issuer = (issuer != null && !issuer.isBlank()) ? issuer.trim() : "cineflick-api";
        this.expirationMs = expirationMs;
        this.rememberExpirationMs = rememberExpirationMs;
        this.revokedTokenRepo = revokedTokenRepo;
        this.jsonSerializer = new JacksonSerializer(objectMapper);
        this.jsonDeserializer = new JacksonDeserializer(objectMapper);
    }

    public String generateToken(Long userId, String email, String role, boolean remember) {
        Instant now = Instant.now();
        long ttlMs = remember ? rememberExpirationMs : expirationMs;
        Instant expiresAt = now.plusMillis(Math.max(1000L, ttlMs));
        String resolvedRole = (role != null && !role.isBlank()) ? role.trim().toUpperCase() : "USER";

        return Jwts.builder()
                .json(jsonSerializer)
                .id(UUID.randomUUID().toString())
                .issuer(issuer)
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .claim("email", email)
                .claim("role", resolvedRole)
                .claim("remember", remember)
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Optional<Claims> parseVerifiedClaims(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(issuer)
                    .json(jsonDeserializer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String jti = claims.getId();
            if (jti != null && !jti.isBlank() && revokedTokenRepo.existsByJti(jti)) {
                return Optional.empty();
            }
            return Optional.of(claims);
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public Long extractUserIdIfValid(String token) {
        return parseVerifiedClaims(token)
                .map(claims -> {
                    String sub = claims.getSubject();
                    if (sub == null || sub.isBlank()) {
                        return null;
                    }
                    try {
                        return Long.parseLong(sub);
                    } catch (NumberFormatException ex) {
                        return null;
                    }
                })
                .orElse(null);
    }

    @Transactional
    public void revokeToken(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        revokedTokenRepo.deleteByExpiresAtBefore(Instant.now());
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(issuer)
                    .json(jsonDeserializer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String jti = claims.getId();
            if (jti == null || jti.isBlank() || revokedTokenRepo.existsByJti(jti)) {
                return;
            }
            RevokedToken entry = new RevokedToken();
            entry.setJti(jti);
            if (claims.getSubject() != null && !claims.getSubject().isBlank()) {
                try {
                    entry.setUserId(Long.parseLong(claims.getSubject()));
                } catch (NumberFormatException ignored) {
                    // userId optional if non-numeric subject
                }
            }
            Date exp = claims.getExpiration();
            entry.setExpiresAt(exp != null ? exp.toInstant() : Instant.now().plusMillis(expirationMs));
            entry.setRevokedAt(Instant.now());
            revokedTokenRepo.save(entry);
        } catch (ExpiredJwtException ex) {
            // Already expired tokens cannot be accepted anymore
        } catch (JwtException | IllegalArgumentException ignored) {
            // Invalid tokens are rejected automatically
        }
    }

    private static byte[] deriveMinimum256BitKey(String secret) {
        byte[] raw = (secret != null ? secret : "").getBytes(StandardCharsets.UTF_8);
        if (raw.length >= 32) {
            return raw;
        }
        try {
            return MessageDigest.getInstance("SHA-256").digest(raw);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable for JWT key derivation", ex);
        }
    }

    private static final class JacksonSerializer implements Serializer<Map<String, ?>> {
        private final ObjectMapper objectMapper;

        private JacksonSerializer(ObjectMapper objectMapper) {
            this.objectMapper = objectMapper;
        }

        @Override
        public byte[] serialize(Map<String, ?> map) throws SerializationException {
            try {
                return objectMapper.writeValueAsBytes(map);
            } catch (Exception ex) {
                throw new SerializationException("Failed to serialize JWT claims", ex);
            }
        }

        @Override
        public void serialize(Map<String, ?> map, OutputStream out) throws SerializationException {
            try {
                objectMapper.writeValue(out, map);
            } catch (Exception ex) {
                throw new SerializationException("Failed to write serialized JWT claims", ex);
            }
        }
    }

    private static final class JacksonDeserializer implements Deserializer<Map<String, ?>> {
        private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
        private final ObjectMapper objectMapper;

        private JacksonDeserializer(ObjectMapper objectMapper) {
            this.objectMapper = objectMapper;
        }

        @Override
        public Map<String, ?> deserialize(byte[] bytes) throws DeserializationException {
            try {
                return objectMapper.readValue(bytes, MAP_TYPE);
            } catch (Exception ex) {
                throw new DeserializationException("Failed to deserialize JWT claims", ex);
            }
        }

        @Override
        public Map<String, ?> deserialize(Reader reader) throws DeserializationException {
            try {
                return objectMapper.readValue(reader, MAP_TYPE);
            } catch (Exception ex) {
                throw new DeserializationException("Failed to read deserialized JWT claims", ex);
            }
        }
    }
}
