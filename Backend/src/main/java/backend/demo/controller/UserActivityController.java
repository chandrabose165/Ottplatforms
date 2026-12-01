package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.service.UserActivityService;
import jakarta.validation.Valid;
import java.util.Locale;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class UserActivityController {

    private final UserActivityService activityService;

    public UserActivityController(UserActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping("/favorites")
    public ResponseEntity<FavoritesResponse> getFavorites() {
        return ResponseEntity.ok(activityService.getFavorites(SecurityUtils.requireUserId()));
    }

    @PostMapping("/favorites/{mediaId}")
    public ResponseEntity<FavoritesResponse> addFavorite(@PathVariable String mediaId) {
        return ResponseEntity.ok(activityService.addFavorite(SecurityUtils.requireUserId(), mediaId));
    }

    @PutMapping("/favorites/{mediaId}/toggle")
    public ResponseEntity<FavoritesResponse> toggleFavorite(@PathVariable String mediaId) {
        return ResponseEntity.ok(activityService.toggleFavorite(SecurityUtils.requireUserId(), mediaId));
    }

    @DeleteMapping("/favorites/{mediaId}")
    public ResponseEntity<FavoritesResponse> removeFavorite(@PathVariable String mediaId) {
        return ResponseEntity.ok(activityService.removeFavorite(SecurityUtils.requireUserId(), mediaId));
    }

    @GetMapping("/watch-counts")
    public ResponseEntity<Map<String, Map<String, Integer>>> getWatchCounts() {
        return ResponseEntity.ok(activityService.getWatchCounts(SecurityUtils.requireUserId()));
    }

    @PostMapping("/playback/start")
    public ResponseEntity<PlaybackStateResponse> startPlayback(@RequestBody StartPlaybackRequest request) {
        return ResponseEntity.ok(activityService.startPlayback(SecurityUtils.requireUserId(), request));
    }

    @PutMapping("/playback/{mediaId}/progress")
    public ResponseEntity<PlaybackStateResponse> updatePlaybackProgress(
            @PathVariable String mediaId,
            @Valid @RequestBody UpdatePlaybackProgressRequest request) {
        return ResponseEntity.ok(activityService.updatePlaybackProgress(
                SecurityUtils.requireUserId(), mediaId, request));
    }

    @GetMapping("/playback/{mediaId}/stream")
    public ResponseEntity<PlaybackStreamResponse> getPlaybackStream(
            @PathVariable String mediaId,
            @RequestParam(required = false, defaultValue = "Person") String profileId,
            @RequestParam(required = false) String quality,
            @RequestParam(required = false) String audio,
            @RequestParam(required = false) String subs) {
        return ResponseEntity.ok(activityService.getPlaybackStream(
                SecurityUtils.optionalUserId(), mediaId, profileId, quality, audio, subs));
    }

    @PutMapping("/playback/{mediaId}/tracks")
    public ResponseEntity<PlaybackStreamResponse> updatePlaybackTracks(
            @PathVariable String mediaId,
            @RequestBody(required = false) UpdatePlaybackTracksRequest request) {
        return ResponseEntity.ok(activityService.updatePlaybackTracks(
                SecurityUtils.optionalUserId(), mediaId, request));
    }

    @GetMapping(value = "/playback/{mediaId}/subtitles.vtt", produces = "text/vtt")
    public ResponseEntity<String> getSubtitlesVtt(
            @PathVariable String mediaId,
            @RequestParam(required = false, defaultValue = "English") String lang) {
        return ResponseEntity.ok(activityService.getWebVttSubtitles(mediaId, lang));
    }

    @GetMapping("/playback/{mediaId}/hls/{*assetPath}")
    public ResponseEntity<Resource> streamHlsAsset(
            @PathVariable String mediaId,
            @PathVariable String assetPath) {
        SecurityUtils.requireUserId();
        Resource resource = activityService.loadHlsAsset(mediaId, assetPath, SecurityUtils.isAdmin());
        return buildHlsResponse(resource, assetPath);
    }

    @GetMapping("/media-assets/{mediaId}/poster/{filename}")
    public ResponseEntity<Resource> getPosterAsset(
            @PathVariable String mediaId,
            @PathVariable String filename) {
        return serveMediaAssetFile(mediaId, "poster", filename);
    }

    @GetMapping("/media-assets/{mediaId}/backdrop/{filename}")
    public ResponseEntity<Resource> getBackdropAsset(
            @PathVariable String mediaId,
            @PathVariable String filename) {
        return serveMediaAssetFile(mediaId, "backdrop", filename);
    }

    @GetMapping("/media-assets/{mediaId}/trailer/{filename}")
    public ResponseEntity<Resource> getTrailerAsset(
            @PathVariable String mediaId,
            @PathVariable String filename) {
        return serveMediaAssetFile(mediaId, "trailer", filename);
    }

    public static ResponseEntity<Resource> buildHlsResponse(Resource resource, String assetPath) {
        String lower = assetPath.toLowerCase(Locale.ROOT);
        MediaType contentType;
        if (lower.endsWith(".m3u8")) {
            contentType = MediaType.parseMediaType("application/vnd.apple.mpegurl");
        } else if (lower.endsWith(".ts")) {
            contentType = MediaType.parseMediaType("video/mp2t");
        } else if (lower.endsWith(".m4s")) {
            contentType = MediaType.parseMediaType("video/iso.segment");
        } else if (lower.endsWith(".vtt")) {
            contentType = MediaType.parseMediaType("text/vtt;charset=UTF-8");
        } else {
            contentType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(contentType)
                .body(resource);
    }

    private ResponseEntity<Resource> serveMediaAssetFile(String mediaId, String kind, String filename) {
        Resource resource = activityService.loadMediaAsset(mediaId, kind, filename);
        String lower = filename.toLowerCase(Locale.ROOT);
        MediaType type;
        if (lower.endsWith(".png")) {
            type = MediaType.IMAGE_PNG;
        } else if (lower.endsWith(".webp")) {
            type = MediaType.parseMediaType("image/webp");
        } else if (lower.endsWith(".mp4") || lower.endsWith(".m4v")) {
            type = MediaType.parseMediaType("video/mp4");
        } else if (lower.endsWith(".webm")) {
            type = MediaType.parseMediaType("video/webm");
        } else if (lower.endsWith(".mov")) {
            type = MediaType.parseMediaType("video/quicktime");
        } else {
            type = MediaType.IMAGE_JPEG;
        }
        return ResponseEntity.ok()
                .contentType(type)
                .body(resource);
    }

    @GetMapping("/ratings")
    public ResponseEntity<Map<String, Integer>> getUserRatings() {
        return ResponseEntity.ok(activityService.getUserRatings(SecurityUtils.requireUserId()));
    }

    @GetMapping("/ratings/{mediaId}")
    public ResponseEntity<MediaRatingResponse> getRating(@PathVariable String mediaId) {
        return ResponseEntity.ok(activityService.getRating(SecurityUtils.requireUserId(), mediaId));
    }

    @PutMapping("/ratings/{mediaId}")
    public ResponseEntity<MediaRatingResponse> rateMedia(
            @PathVariable String mediaId,
            @Valid @RequestBody RateMediaRequest request) {
        return ResponseEntity.ok(activityService.rateMedia(SecurityUtils.requireUserId(), mediaId, request));
    }
}
