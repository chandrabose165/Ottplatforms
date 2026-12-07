package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.CatalogDtos.UserPlaybackPreferenceRequest;
import backend.demo.dto.CatalogDtos.UserPlaybackPreferenceResponse;
import backend.demo.service.UserPlaybackPreferenceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/me/playback-preferences")
public class UserPlaybackPreferenceController {

    private final UserPlaybackPreferenceService preferenceService;

    public UserPlaybackPreferenceController(UserPlaybackPreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    @GetMapping
    public ResponseEntity<UserPlaybackPreferenceResponse> getMyPlaybackPreferences() {
        return ResponseEntity.ok(preferenceService.getPreferences(SecurityUtils.requireUserId()));
    }

    @PutMapping
    public ResponseEntity<UserPlaybackPreferenceResponse> updateMyPlaybackPreferences(
            @RequestBody(required = false) UserPlaybackPreferenceRequest request) {
        return ResponseEntity.ok(preferenceService.updatePreferences(SecurityUtils.requireUserId(), request));
    }
}
