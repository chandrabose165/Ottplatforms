package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.FeatureDtos.SportsEventResponse;
import backend.demo.service.CatalogService;
import backend.demo.service.ExternalSportsSyncService;
import backend.demo.service.UserActivityService;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sports")
public class SportsController {

    private final CatalogService catalogService;
    private final ExternalSportsSyncService externalSportsSyncService;
    private final UserActivityService activityService;

    public SportsController(
            CatalogService catalogService,
            ExternalSportsSyncService externalSportsSyncService,
            UserActivityService activityService) {
        this.catalogService = catalogService;
        this.externalSportsSyncService = externalSportsSyncService;
        this.activityService = activityService;
    }

    @GetMapping("/categories")
    public ResponseEntity<List<String>> getSportsCategories() {
        return ResponseEntity.ok(catalogService.getSportsCategories());
    }

    @GetMapping("/teams")
    public ResponseEntity<List<SportsTeamResponse>> getSportsTeams(
            @RequestParam(required = false, defaultValue = "All") String sport) {
        return ResponseEntity.ok(catalogService.getSportsTeams(sport));
    }

    @GetMapping("/tournaments")
    public ResponseEntity<List<SportsTournamentResponse>> getSportsTournaments(
            @RequestParam(required = false, defaultValue = "All") String sport) {
        return ResponseEntity.ok(catalogService.getSportsTournaments(sport));
    }

    @GetMapping({"", "/matches"})
    public ResponseEntity<List<SportsEventResponse>> getSportsEvents(
            @RequestParam(required = false, defaultValue = "All") String sport,
            @RequestParam(required = false, defaultValue = "All") String status,
            @RequestParam(required = false) String tournamentId) {
        return ResponseEntity.ok(catalogService.getSportsEvents(sport, status, tournamentId));
    }

    @GetMapping("/matches/{id}")
    public ResponseEntity<SportsEventResponse> getSportsMatch(@PathVariable String id) {
        return ResponseEntity.ok(catalogService.getSportsEventById(id));
    }

    @GetMapping("/matches/{id}/stream")
    public ResponseEntity<SportsHighlightStreamResponse> getSportsMatchStream(@PathVariable String id) {
        return ResponseEntity.ok(catalogService.getSportsStream(SecurityUtils.requireUserId(), id));
    }

    @GetMapping("/matches/{eventId}/hls/{*assetPath}")
    public ResponseEntity<Resource> streamSportsHlsAsset(
            @PathVariable String eventId,
            @PathVariable String assetPath) {
        SecurityUtils.requireUserId();
        Resource resource = activityService.loadHlsAsset("sport-" + eventId, assetPath, SecurityUtils.isAdmin());
        return UserActivityController.buildHlsResponse(resource, assetPath);
    }

    @GetMapping("/external-status")
    public ResponseEntity<ExternalSportsStatusResponse> getExternalSportsStatus() {
        return ResponseEntity.ok(externalSportsSyncService.getStatus());
    }
}
