package backend.demo.service;

import backend.demo.entity.MediaItem;
import backend.demo.entity.ParentalControlSettings;
import backend.demo.entity.UserProfile;
import backend.demo.exception.ApiException;
import backend.demo.repository.ParentalControlRepository;
import backend.demo.repository.UserProfileRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ParentalPolicyService {

    private static final Map<String, Integer> RATING_ORDER = Map.ofEntries(
            Map.entry("U", 1),
            Map.entry("G", 1),
            Map.entry("UA 7+", 2),
            Map.entry("PG", 2),
            Map.entry("UA 13+", 3),
            Map.entry("PG-13", 3),
            Map.entry("UA 16+", 4),
            Map.entry("16+", 4),
            Map.entry("A", 5),
            Map.entry("R", 5),
            Map.entry("18+", 5)
    );

    private final ParentalControlRepository parentalRepo;
    private final UserProfileRepository profileRepo;

    public ParentalPolicyService(
            ParentalControlRepository parentalRepo,
            UserProfileRepository profileRepo) {
        this.parentalRepo = parentalRepo;
        this.profileRepo = profileRepo;
    }

    public boolean isKidsProfile(Long userId, String profileId) {
        if (profileId != null && "Kids".equalsIgnoreCase(profileId.trim())) {
            return true;
        }
        if (userId != null && profileId != null && !profileId.isBlank()) {
            return profileRepo.findByUserIdAndProfileId(userId, profileId.trim())
                    .map(p -> "kids".equalsIgnoreCase(p.getIcon()) || "Kids".equalsIgnoreCase(p.getLabel()))
                    .orElse(false);
        }
        return false;
    }

    public boolean isAllowedForViewer(MediaItem item, Long userId, String profileId) {
        if (item == null || !item.isAvailableToUsers()) {
            return false;
        }
        boolean kidsContext = isKidsProfile(userId, profileId);
        ParentalControlSettings settings = userId != null
                ? parentalRepo.findByUserId(userId).orElse(null)
                : null;
        if (settings != null && settings.isKidsModeLocked()) {
            kidsContext = true;
        }

        if (kidsContext && !isKidsSafe(item)) {
            return false;
        }

        if (settings != null) {
            int maxRank = rankOf(settings.getMaxAgeRating(), 5);
            int itemRank = rankOf(item.getAgeRating(), item.isKidsFriendly() ? 1 : 3);
            if (itemRank > maxRank) {
                return false;
            }
            List<String> restricted = settings.getRestrictedGenres();
            if (restricted != null && !restricted.isEmpty() && item.getGenre() != null) {
                String gLower = item.getGenre().trim().toLowerCase(Locale.ROOT);
                for (String rg : restricted) {
                    if (rg != null && rg.trim().toLowerCase(Locale.ROOT).equals(gLower)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public void enforceAllowedForPlayback(MediaItem item, Long userId, String profileId) {
        if (!isAllowedForViewer(item, userId, profileId)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "This title is restricted by Kids profile or Parental Controls");
        }
    }

    private boolean isKidsSafe(MediaItem item) {
        if (item.isKidsFriendly()) {
            return true;
        }
        int rank = rankOf(item.getAgeRating(), 3);
        return rank <= 2;
    }

    private int rankOf(String ageRating, int defaultRank) {
        if (ageRating == null || ageRating.isBlank()) {
            return defaultRank;
        }
        Integer exact = RATING_ORDER.get(ageRating.trim().toUpperCase(Locale.ROOT));
        if (exact != null) {
            return exact;
        }
        String norm = ageRating.trim().toUpperCase(Locale.ROOT);
        if (norm.contains("18") || norm.equals("A") || norm.contains("ADULT")) return 5;
        if (norm.contains("16")) return 4;
        if (norm.contains("13")) return 3;
        if (norm.contains("7") || norm.contains("PG")) return 2;
        if (norm.equals("U") || norm.equals("G") || norm.contains("KIDS")) return 1;
        return defaultRank;
    }
}
