package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.CatalogDtos.GameHistoryResponse;
import backend.demo.dto.CatalogDtos.GameResponse;
import backend.demo.dto.FeatureDtos.GameLaunchResponse;
import backend.demo.service.CatalogService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/games")
public class GameController {

    private final CatalogService catalogService;

    public GameController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public ResponseEntity<List<GameResponse>> getGames(
            @RequestParam(required = false, defaultValue = "All games") String category,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(catalogService.getGames(category, q));
    }

    @GetMapping("/categories")
    public ResponseEntity<List<String>> getGameCategories() {
        return ResponseEntity.ok(catalogService.getGameCategories());
    }

    @GetMapping("/history")
    public ResponseEntity<List<GameHistoryResponse>> getGameHistory(
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getGameHistory(SecurityUtils.requireUserId(), profileId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<GameResponse> getGameById(@PathVariable String id) {
        return ResponseEntity.ok(catalogService.getGameById(id));
    }

    @PostMapping("/{id}/launch")
    public ResponseEntity<GameLaunchResponse> launchGame(
            @PathVariable String id,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.launchGame(SecurityUtils.optionalUserId(), profileId, id));
    }
}
