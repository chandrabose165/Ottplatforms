package backend.demo.service;

import backend.demo.dto.CatalogDtos.UserPlaybackPreferenceRequest;
import backend.demo.dto.CatalogDtos.UserPlaybackPreferenceResponse;
import backend.demo.entity.UserAccount;
import backend.demo.entity.UserPlaybackPreference;
import backend.demo.exception.ApiException;
import backend.demo.repository.UserAccountRepository;
import backend.demo.repository.UserPlaybackPreferenceRepository;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserPlaybackPreferenceService {

    private static final Map<String, String> LANGUAGE_ALIASES = Map.ofEntries(
            Map.entry("te", "te"), Map.entry("tel", "te"), Map.entry("telugu", "te"),
            Map.entry("hi", "hi"), Map.entry("hin", "hi"), Map.entry("hindi", "hi"),
            Map.entry("ta", "ta"), Map.entry("tam", "ta"), Map.entry("tamil", "ta"),
            Map.entry("ml", "ml"), Map.entry("mal", "ml"), Map.entry("malayalam", "ml"),
            Map.entry("kn", "kn"), Map.entry("kan", "kn"), Map.entry("kannada", "kn"),
            Map.entry("en", "en"), Map.entry("eng", "en"), Map.entry("english", "en"),
            Map.entry("bn", "bn"), Map.entry("ben", "bn"), Map.entry("bengali", "bn"),
            Map.entry("mr", "mr"), Map.entry("mar", "mr"), Map.entry("marathi", "mr"),
            Map.entry("pa", "pa"), Map.entry("pan", "pa"), Map.entry("punjabi", "pa"),
            Map.entry("es", "es"), Map.entry("spa", "es"), Map.entry("spanish", "es"),
            Map.entry("fr", "fr"), Map.entry("fra", "fr"), Map.entry("french", "fr"),
            Map.entry("de", "de"), Map.entry("deu", "de"), Map.entry("german", "de"),
            Map.entry("ja", "ja"), Map.entry("jpn", "ja"), Map.entry("japanese", "ja"),
            Map.entry("ko", "ko"), Map.entry("kor", "ko"), Map.entry("korean", "ko")
    );

    private final UserPlaybackPreferenceRepository prefRepo;
    private final UserAccountRepository userRepo;

    public UserPlaybackPreferenceService(
            UserPlaybackPreferenceRepository prefRepo,
            UserAccountRepository userRepo) {
        this.prefRepo = prefRepo;
        this.userRepo = userRepo;
    }

    public UserPlaybackPreferenceResponse getPreferences(Long userId) {
        if (userId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return prefRepo.findByUserId(userId)
                .map(p -> new UserPlaybackPreferenceResponse(
                        p.getPreferredAudioLanguage(),
                        p.getPreferredSubtitleLanguage(),
                        p.getUpdatedAt()))
                .orElseGet(() -> new UserPlaybackPreferenceResponse(null, null, null));
    }

    public UserPlaybackPreference findEntity(Long userId) {
        if (userId == null) return null;
        return prefRepo.findByUserId(userId).orElse(null);
    }

    @Transactional
    public UserPlaybackPreferenceResponse updatePreferences(Long userId, UserPlaybackPreferenceRequest request) {
        if (userId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        UserAccount user = userRepo.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));

        UserPlaybackPreference pref = prefRepo.findByUserId(userId).orElseGet(() -> {
            UserPlaybackPreference p = new UserPlaybackPreference();
            p.setUser(user);
            return p;
        });

        if (request != null) {
            if (request.audioLanguage() != null) {
                pref.setPreferredAudioLanguage(normalizeAudioLanguageCode(request.audioLanguage()));
            }
            if (request.subtitleLanguage() != null) {
                pref.setPreferredSubtitleLanguage(normalizeSubtitleLanguageCode(request.subtitleLanguage()));
            }
        }
        pref.setUpdatedAt(Instant.now());
        pref = prefRepo.save(pref);

        return new UserPlaybackPreferenceResponse(
                pref.getPreferredAudioLanguage(),
                pref.getPreferredSubtitleLanguage(),
                pref.getUpdatedAt());
    }

    @Transactional
    public void recordPlaybackTrackSelection(Long userId, String audioSelector, String subtitleSelector) {
        if (userId == null) return;
        String normAudio = normalizeAudioLanguageCode(audioSelector);
        String normSub = normalizeSubtitleLanguageCode(subtitleSelector);
        if (normAudio == null && normSub == null) return;

        UserAccount user = userRepo.findById(userId).orElse(null);
        if (user == null) return;

        UserPlaybackPreference pref = prefRepo.findByUserId(userId).orElseGet(() -> {
            UserPlaybackPreference p = new UserPlaybackPreference();
            p.setUser(user);
            return p;
        });
        if (normAudio != null) {
            pref.setPreferredAudioLanguage(normAudio);
        }
        if (normSub != null) {
            pref.setPreferredSubtitleLanguage(normSub);
        }
        pref.setUpdatedAt(Instant.now());
        prefRepo.save(pref);
    }

    public String normalizeAudioLanguageCode(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String cleaned = raw.trim().toLowerCase(Locale.ROOT);
        int paren = cleaned.indexOf('(');
        if (paren > 0) {
            cleaned = cleaned.substring(0, paren).trim();
        }
        String alias = LANGUAGE_ALIASES.get(cleaned);
        if (alias != null) return alias;
        String alpha = cleaned.replaceAll("[^a-z-]", "");
        if (alpha.isBlank()) return null;
        return LANGUAGE_ALIASES.getOrDefault(alpha, alpha.length() > 8 ? alpha.substring(0, 8) : alpha);
    }

    public String normalizeSubtitleLanguageCode(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if ("off".equalsIgnoreCase(trimmed) || "none".equalsIgnoreCase(trimmed)) {
            return "off";
        }
        return normalizeAudioLanguageCode(trimmed);
    }
}
