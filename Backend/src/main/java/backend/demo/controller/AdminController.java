package backend.demo.controller;

import backend.demo.dto.AdminDtos.*;
import backend.demo.dto.AuthDtos.UserResponse;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.service.AdminService;
import backend.demo.service.MediaProcessingService;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final MediaProcessingService processingService;

    public AdminController(AdminService adminService, MediaProcessingService processingService) {
        this.adminService = adminService;
        this.processingService = processingService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardResponse> getDashboard() {
        return ResponseEntity.ok(adminService.getDashboard());
    }

    @GetMapping("/content")
    public ResponseEntity<List<MediaResponse>> getContent(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(adminService.getContent(q));
    }

    @PostMapping("/content")
    public ResponseEntity<MediaResponse> createContent(@Valid @RequestBody CreateContentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createContent(request));
    }

    @PostMapping(value = "/content/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadContent(
            @RequestParam("title") String title,
            @RequestParam(value = "type", required = false, defaultValue = "Movie") String type,
            @RequestParam(value = "genre", required = false, defaultValue = "Action") String genre,
            @RequestParam(value = "description", required = false, defaultValue = "") String description,
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "originalLanguage", required = false, defaultValue = "Telugu") String originalLanguage,
            @RequestParam(value = "languages", required = false) String languagesCsv,
            @RequestParam(value = "rating", required = false, defaultValue = "7.5") String rating,
            @RequestParam(value = "durationMinutes", required = false) Integer durationMinutes,
            @RequestParam(value = "seasons", required = false) Integer seasons,
            @RequestParam(value = "episodes", required = false) Integer episodes,
            @RequestParam(value = "episodeDurationMinutes", required = false) Integer episodeDurationMinutes,
            @RequestParam(value = "seriesStatus", required = false) String seriesStatus,
            @RequestParam(value = "imageUrl", required = false) String imageUrl,
            @RequestParam(value = "posterFile", required = false) MultipartFile posterFile,
            @RequestParam(value = "videoFile", required = false) MultipartFile videoFile,
            @RequestParam(value = "published", required = false, defaultValue = "true") Boolean published) {
        List<String> langs = (languagesCsv != null && !languagesCsv.isBlank())
                ? Arrays.stream(languagesCsv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                : List.of(originalLanguage);
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.uploadContentWithVideo(
                title, type, genre, description, year, originalLanguage, langs, rating,
                durationMinutes, seasons, episodes, episodeDurationMinutes, seriesStatus,
                imageUrl, posterFile, videoFile, published));
    }

    @GetMapping("/content/{id}/media")
    public ResponseEntity<MediaAssetsResponse> getMediaAssets(@PathVariable String id) {
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @PutMapping("/content/{id}")
    public ResponseEntity<MediaAssetsResponse> updateContent(
            @PathVariable String id,
            @Valid @RequestBody UpdateContentRequest request) {
        return ResponseEntity.ok(adminService.updateContentMetadata(id, request));
    }

    @PostMapping(value = "/content/{id}/video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadMovieVideo(
            @PathVariable String id,
            @RequestParam("file") MultipartFile videoFile) {
        return ResponseEntity.ok(adminService.uploadVideoForExistingContent(id, videoFile));
    }

    @PostMapping(value = "/content/{id}/poster", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadMoviePoster(
            @PathVariable String id,
            @RequestParam("file") MultipartFile posterFile) {
        return ResponseEntity.ok(adminService.uploadPosterForExistingContent(id, posterFile));
    }

    @PostMapping("/content/{id}/retry")
    public ResponseEntity<MediaAssetsResponse> retryProcessing(@PathVariable String id) {
        return ResponseEntity.ok(adminService.retryProcessing(id));
    }

    @GetMapping("/content/{id}/audio")
    public ResponseEntity<List<PlayerAudioOption>> getAudioTracks(@PathVariable String id) {
        return ResponseEntity.ok(adminService.getMediaAssets(id).audioTracks());
    }

    @PostMapping(value = "/content/{id}/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> addAudioTrack(
            @PathVariable String id,
            @RequestParam("file") MultipartFile audioFile,
            @RequestParam("languageCode") String languageCode,
            @RequestParam(value = "languageName", required = false) String languageName,
            @RequestParam(value = "trackName", required = false) String trackName,
            @RequestParam(value = "defaultTrack", required = false, defaultValue = "false") boolean defaultTrack) {
        processingService.addDubbedAudioTrack(id, audioFile, languageCode, languageName, trackName, defaultTrack);
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.getMediaAssets(id));
    }

    @PatchMapping("/content/{id}/audio/{trackId}/default")
    public ResponseEntity<MediaAssetsResponse> setDefaultAudioTrack(
            @PathVariable String id,
            @PathVariable Long trackId) {
        processingService.setDefaultAudioTrack(id, trackId);
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @DeleteMapping("/content/{id}/audio/{trackId}")
    public ResponseEntity<MediaAssetsResponse> removeAudioTrack(
            @PathVariable String id,
            @PathVariable Long trackId) {
        processingService.removeAudioTrack(id, trackId);
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @GetMapping("/content/{id}/subtitles")
    public ResponseEntity<List<PlayerSubtitleOption>> getSubtitleTracks(@PathVariable String id) {
        return ResponseEntity.ok(adminService.getMediaAssets(id).subtitleTracks());
    }

    @PostMapping(value = "/content/{id}/subtitles", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> addSubtitleTrack(
            @PathVariable String id,
            @RequestParam("file") MultipartFile subtitleFile,
            @RequestParam("languageCode") String languageCode,
            @RequestParam(value = "languageName", required = false) String languageName,
            @RequestParam(value = "displayName", required = false) String displayName,
            @RequestParam(value = "defaultTrack", required = false, defaultValue = "false") boolean defaultTrack) {
        processingService.addSubtitleTrack(id, subtitleFile, languageCode, languageName, displayName, defaultTrack);
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.getMediaAssets(id));
    }

    @PatchMapping("/content/{id}/subtitles/{subId}/default")
    public ResponseEntity<MediaAssetsResponse> setDefaultSubtitleTrack(
            @PathVariable String id,
            @PathVariable Long subId) {
        processingService.setDefaultSubtitleTrack(id, subId);
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @DeleteMapping("/content/{id}/subtitles/{subId}")
    public ResponseEntity<MediaAssetsResponse> removeSubtitleTrack(
            @PathVariable String id,
            @PathVariable Long subId) {
        processingService.removeSubtitleTrack(id, subId);
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @PatchMapping("/content/{id}/publish")
    public ResponseEntity<MediaResponse> togglePublish(@PathVariable String id) {
        return ResponseEntity.ok(adminService.togglePublish(id));
    }

    @DeleteMapping("/content/{id}")
    public ResponseEntity<Void> deleteContent(@PathVariable String id) {
        adminService.deleteContent(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> getUsers(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(adminService.getUsers(q));
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<UserResponse> toggleUserStatus(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.toggleUserStatus(id));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        adminService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/analytics")
    public ResponseEntity<AnalyticsResponse> getAnalytics(
            @RequestParam(required = false, defaultValue = "30 days") String range) {
        return ResponseEntity.ok(adminService.getAnalytics(range));
    }

    @GetMapping("/payments")
    public ResponseEntity<List<AdminPaymentResponse>> getPayments(
            @RequestParam(required = false, defaultValue = "All") String status) {
        return ResponseEntity.ok(adminService.getPayments(status));
    }

    @PatchMapping("/payments/{id}/refund")
    public ResponseEntity<AdminPaymentResponse> refundPayment(@PathVariable String id) {
        return ResponseEntity.ok(adminService.refundPayment(id));
    }

    @GetMapping("/settings")
    public ResponseEntity<PlatformSettingsResponse> getSettings() {
        return ResponseEntity.ok(adminService.getSettings());
    }

    @PutMapping("/settings")
    public ResponseEntity<PlatformSettingsResponse> updateSettings(
            @RequestBody UpdatePlatformSettingsRequest request) {
        return ResponseEntity.ok(adminService.updateSettings(request));
    }
}
