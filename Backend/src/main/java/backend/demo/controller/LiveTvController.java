package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.FeatureDtos.LiveChannelWatchResponse;
import backend.demo.service.CatalogService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/live-tv")
public class LiveTvController {

    private final CatalogService catalogService;

    public LiveTvController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping({"", "/channels"})
    public ResponseEntity<List<LiveChannelResponse>> getLiveChannels(
            @RequestParam(required = false, defaultValue = "All") String category,
            @RequestParam(required = false, defaultValue = "All") String language,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(catalogService.getLiveChannels(category, language, q));
    }

    @GetMapping("/channels/{id}")
    public ResponseEntity<LiveChannelResponse> getLiveChannel(@PathVariable Long id) {
        return ResponseEntity.ok(catalogService.getLiveChannelById(id));
    }

    @GetMapping("/programs")
    public ResponseEntity<List<LiveProgramResponse>> getLivePrograms(
            @RequestParam(required = false) Long channelId) {
        return ResponseEntity.ok(catalogService.getLivePrograms(channelId));
    }

    @PostMapping({"/{id}/watch", "/channels/{id}/watch"})
    public ResponseEntity<LiveChannelWatchResponse> watchLiveChannel(@PathVariable Long id) {
        return ResponseEntity.ok(catalogService.watchLiveChannel(SecurityUtils.requireUserId(), id));
    }

    @GetMapping("/channels/{id}/stream")
    public ResponseEntity<LiveChannelWatchResponse> getLiveChannelStream(@PathVariable Long id) {
        return ResponseEntity.ok(catalogService.watchLiveChannel(SecurityUtils.requireUserId(), id));
    }
}
