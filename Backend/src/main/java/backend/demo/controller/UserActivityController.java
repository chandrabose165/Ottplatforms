package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.service.UserActivityService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourceRegion;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRange;
import org.springframework.http.HttpStatus;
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
        Long userId = SecurityUtils.requireUserId();
        Resource resource = activityService.loadHlsAsset(mediaId, assetPath, userId, SecurityUtils.isAdmin());
        return buildHlsResponse(resource, assetPath);
    }

    @GetMapping("/media-assets/{mediaId}/poster/{filename}")
    public ResponseEntity<ResourceRegion> getPosterAsset(
            @PathVariable String mediaId,
            @PathVariable String filename,
            @RequestHeader HttpHeaders headers) {
        return serveMediaAssetFile(mediaId, "poster", filename, headers);
    }

    @GetMapping("/media-assets/{mediaId}/backdrop/{filename}")
    public ResponseEntity<ResourceRegion> getBackdropAsset(
            @PathVariable String mediaId,
            @PathVariable String filename,
            @RequestHeader HttpHeaders headers) {
        return serveMediaAssetFile(mediaId, "backdrop", filename, headers);
    }

    @GetMapping("/media-assets/{mediaId}/thumbnail/{filename}")
    public ResponseEntity<ResourceRegion> getThumbnailAsset(
            @PathVariable String mediaId,
            @PathVariable String filename,
            @RequestHeader HttpHeaders headers) {
        return serveMediaAssetFile(mediaId, "thumbnail", filename, headers);
    }

    @GetMapping("/media-assets/{mediaId}/trailer/{filename}")
    public ResponseEntity<ResourceRegion> getTrailerAsset(
            @PathVariable String mediaId,
            @PathVariable String filename,
            @RequestHeader HttpHeaders headers) {
        return serveMediaAssetFile(mediaId, "trailer", filename, headers);
    }

    @GetMapping("/media-assets/{mediaId}/preview/{filename}")
    public ResponseEntity<ResourceRegion> getPreviewAsset(
            @PathVariable String mediaId,
            @PathVariable String filename,
            @RequestHeader HttpHeaders headers) {
        Resource preview = "guest_preview.mp4".equalsIgnoreCase(filename)
                ? activityService.loadGuestPreviewAsset(mediaId, SecurityUtils.optionalUserId())
                : activityService.loadMediaAsset(mediaId, "preview", filename);
        return serveMediaAssetFile(preview, filename, headers);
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
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .contentType(contentType)
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .cacheControl(lower.endsWith(".m3u8")
                        ? CacheControl.noCache()
                        : CacheControl.maxAge(300, TimeUnit.SECONDS).cachePrivate());
        try {
            long len = resource.contentLength();
            if (len >= 0) {
                builder.contentLength(len);
            }
        } catch (IOException ignored) {
            // Length header optional if stream cannot report size
        }
        return builder.body(resource);
    }

    private ResponseEntity<ResourceRegion> serveMediaAssetFile(
            String mediaId, String kind, String filename, HttpHeaders headers) {
        Resource resource = activityService.loadMediaAsset(mediaId, kind, filename);
        return serveMediaAssetFile(resource, filename, headers);
    }

    private ResponseEntity<ResourceRegion> serveMediaAssetFile(
            Resource resource, String filename, HttpHeaders headers) {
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
        long contentLength;
        try {
            contentLength = resource.contentLength();
        } catch (IOException ex) {
            contentLength = 0;
        }
        List<HttpRange> ranges = headers != null ? headers.getRange() : List.of();
        long maxChunkBytes = 1024L * 1024L;
        if (ranges.isEmpty() || contentLength <= 0) {
            ResourceRegion fullRegion = new ResourceRegion(resource, 0, Math.max(0, contentLength));
            return ResponseEntity.status(HttpStatus.OK)
                    .contentType(type)
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .cacheControl(CacheControl.maxAge(300, TimeUnit.SECONDS).cachePublic())
                    .body(fullRegion);
        }
        HttpRange range = ranges.get(0);
        long start = range.getRangeStart(contentLength);
        long end = range.getRangeEnd(contentLength);
        long rangeLength = Math.min(maxChunkBytes, Math.max(0, end - start + 1));
        ResourceRegion region = new ResourceRegion(resource, start, rangeLength);
        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                .contentType(type)
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .cacheControl(CacheControl.maxAge(300, TimeUnit.SECONDS).cachePublic())
                .body(region);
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
