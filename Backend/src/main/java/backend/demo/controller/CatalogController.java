package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.FeatureDtos.MediaDetailsResponse;
import backend.demo.service.CatalogService;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private static final List<String> GENRE_LIST = List.of(
            "All", "Action", "Romance", "Horror", "Drama", "Sci-fi", "Documentary", "Thriller");

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "Cineflick Backend"));
    }

    @GetMapping("/genres")
    public ResponseEntity<List<String>> getGenres() {
        return ResponseEntity.ok(GENRE_LIST);
    }

    @GetMapping("/genres/{genre}")
    public ResponseEntity<List<MediaResponse>> getCatalogByGenre(
            @PathVariable String genre,
            @RequestParam(required = false, defaultValue = "All") String type,
            @RequestParam(required = false, defaultValue = "All") String language,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        Long userId = SecurityUtils.optionalUserId();
        return ResponseEntity.ok(catalogService.getCatalog(null, type, genre, language, year, "Home", userId, profileId));
    }

    @GetMapping("/featured")
    public ResponseEntity<List<MediaResponse>> getFeaturedTitles(
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getFeaturedTitles(SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/catalog")
    public ResponseEntity<List<MediaResponse>> getCatalog(
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "All") String type,
            @RequestParam(required = false, defaultValue = "All") String genre,
            @RequestParam(required = false, defaultValue = "All") String language,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false, defaultValue = "Home") String nav,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        Long userId = SecurityUtils.optionalUserId();
        return ResponseEntity.ok(catalogService.getCatalog(q, type, genre, language, year, nav, userId, profileId));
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
}
