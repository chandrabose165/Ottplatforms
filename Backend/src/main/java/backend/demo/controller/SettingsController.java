package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.AuthDtos.PreferencesResponse;
import backend.demo.dto.CatalogDtos.UpdatePreferencesRequest;
import backend.demo.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final AuthService authService;

    public SettingsController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/preferences")
    public ResponseEntity<PreferencesResponse> getPreferences() {
        return ResponseEntity.ok(authService.getPreferences(SecurityUtils.requireUserId()));
    }

    @PutMapping("/preferences")
    public ResponseEntity<PreferencesResponse> updatePreferences(@RequestBody UpdatePreferencesRequest request) {
        return ResponseEntity.ok(authService.updatePreferences(SecurityUtils.requireUserId(), request));
    }
}
