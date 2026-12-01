package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.FeatureDtos.*;
import backend.demo.service.CatalogService;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "Cineflick Backend"));
    }

    @GetMapping("/featured")
    public ResponseEntity<List<MediaResponse>> getFeaturedTitles() {
        return ResponseEntity.ok(catalogService.getFeaturedTitles());
    }

    @GetMapping("/catalog")
    public ResponseEntity<List<MediaResponse>> getCatalog(
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "All") String type,
            @RequestParam(required = false, defaultValue = "All") String genre,
            @RequestParam(required = false, defaultValue = "All") String language,
            @RequestParam(required = false, defaultValue = "Home") String nav,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        Long userId = SecurityUtils.optionalUserId();
        return ResponseEntity.ok(catalogService.getCatalog(q, type, genre, language, nav, userId, profileId));
    }

    @GetMapping("/catalog/home")
    public ResponseEntity<HomeResponse> getHomeFeed(
            @RequestParam(required = false, defaultValue = "Person") String profileId,
            @RequestParam(required = false, defaultValue = "All") String genre) {
        Long userId = SecurityUtils.optionalUserId();
        return ResponseEntity.ok(catalogService.getHomeFeed(userId, profileId, genre));
    }

    @GetMapping("/catalog/{id}")
    public ResponseEntity<MediaResponse> getMediaById(
            @PathVariable String id,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        Long userId = SecurityUtils.optionalUserId();
        return ResponseEntity.ok(catalogService.getMediaById(id, userId, profileId));
    }

    @GetMapping("/catalog/{id}/details")
    public ResponseEntity<MediaDetailsResponse> getMediaDetails(
            @PathVariable String id,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        Long userId = SecurityUtils.optionalUserId();
        return ResponseEntity.ok(catalogService.getMediaDetails(id, userId, profileId));
    }

    @GetMapping("/games")
    public ResponseEntity<List<GameResponse>> getGames(
            @RequestParam(required = false, defaultValue = "All games") String category,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(catalogService.getGames(category, q));
    }

    @PostMapping("/games/{id}/launch")
    public ResponseEntity<GameLaunchResponse> launchGame(@PathVariable String id) {
        return ResponseEntity.ok(catalogService.launchGame(id));
    }

    @GetMapping("/live-tv")
    public ResponseEntity<List<LiveChannelResponse>> getLiveChannels(
            @RequestParam(required = false, defaultValue = "All") String category) {
        return ResponseEntity.ok(catalogService.getLiveChannels(category));
    }

    @PostMapping("/live-tv/{id}/watch")
    public ResponseEntity<LiveChannelWatchResponse> watchLiveChannel(@PathVariable Long id) {
        return ResponseEntity.ok(catalogService.watchLiveChannel(id));
    }

    @GetMapping("/sports")
    public ResponseEntity<List<SportsEventResponse>> getSportsEvents(
            @RequestParam(required = false, defaultValue = "All") String sport,
            @RequestParam(required = false, defaultValue = "All") String status) {
        return ResponseEntity.ok(catalogService.getSportsEvents(sport, status));
    }

    @GetMapping("/kids")
    public ResponseEntity<List<MediaResponse>> getKidsCatalog(
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "All") String genre) {
        return ResponseEntity.ok(catalogService.getKidsCatalog(q, genre));
    }
}
