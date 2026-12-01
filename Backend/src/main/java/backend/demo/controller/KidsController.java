package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.AuthDtos.ProfileResponse;
import backend.demo.dto.CatalogDtos.MediaResponse;
import backend.demo.dto.DtoMapper;
import backend.demo.dto.FeatureDtos.ParentalControlResponse;
import backend.demo.dto.FeatureDtos.UpdateParentalControlRequest;
import backend.demo.repository.UserProfileRepository;
import backend.demo.service.CatalogService;
import backend.demo.service.UserFeaturesService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/kids")
public class KidsController {

    private final CatalogService catalogService;
    private final UserProfileRepository profileRepo;
    private final UserFeaturesService featuresService;

    public KidsController(
            CatalogService catalogService,
            UserProfileRepository profileRepo,
            UserFeaturesService featuresService) {
        this.catalogService = catalogService;
        this.profileRepo = profileRepo;
        this.featuresService = featuresService;
    }

    @GetMapping({"", "/content"})
    public ResponseEntity<List<MediaResponse>> getKidsCatalog(
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "All") String genre,
            @RequestParam(required = false, defaultValue = "All") String category,
            @RequestParam(required = false, defaultValue = "All") String ageGroup,
            @RequestParam(required = false, defaultValue = "Kids") String profileId) {
        return ResponseEntity.ok(catalogService.getKidsCatalog(
                q, genre, category, ageGroup, SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/profiles")
    public ResponseEntity<List<ProfileResponse>> getKidsProfiles() {
        Long userId = SecurityUtils.requireUserId();
        return ResponseEntity.ok(profileRepo.findByUserIdOrderByDefaultProfileDescDbIdAsc(userId).stream()
                .filter(p -> "kids".equalsIgnoreCase(p.getIcon()) || "Kids".equalsIgnoreCase(p.getLabel()))
                .map(DtoMapper::toProfileResponse)
                .toList());
    }

    @GetMapping("/parental-controls")
    public ResponseEntity<ParentalControlResponse> getKidsParentalControls() {
        return ResponseEntity.ok(featuresService.getParentalControls(SecurityUtils.requireUserId()));
    }

    @PutMapping("/parental-controls")
    public ResponseEntity<ParentalControlResponse> updateKidsParentalControls(
            @RequestBody UpdateParentalControlRequest request) {
        return ResponseEntity.ok(featuresService.updateParentalControls(SecurityUtils.requireUserId(), request));
    }
}
