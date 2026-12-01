package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.AuthDtos.ProfileResponse;
import backend.demo.dto.CatalogDtos.CreateProfileRequest;
import backend.demo.service.AuthService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profiles")
public class ProfileController {

    private final AuthService authService;

    public ProfileController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<ProfileResponse>> getProfiles() {
        return ResponseEntity.ok(authService.getProfiles(SecurityUtils.requireUserId()));
    }

    @PostMapping
    public ResponseEntity<ProfileResponse> createProfile(@Valid @RequestBody CreateProfileRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.createProfile(SecurityUtils.requireUserId(), request));
    }

    @DeleteMapping("/{profileId}")
    public ResponseEntity<Void> deleteProfile(@PathVariable String profileId) {
        authService.deleteProfile(SecurityUtils.requireUserId(), profileId);
        return ResponseEntity.noContent().build();
    }
}
