package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.FeatureDtos.*;
import backend.demo.service.UserFeaturesService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class UserFeaturesController {

    private final UserFeaturesService featuresService;

    public UserFeaturesController(UserFeaturesService featuresService) {
        this.featuresService = featuresService;
    }

    @GetMapping("/notifications")
    public ResponseEntity<NotificationsSummaryResponse> getNotifications() {
        return ResponseEntity.ok(featuresService.getNotifications(SecurityUtils.requireUserId()));
    }

    @PatchMapping("/notifications/{id}/read")
    public ResponseEntity<NotificationsSummaryResponse> markNotificationRead(@PathVariable Long id) {
        return ResponseEntity.ok(featuresService.markNotificationRead(SecurityUtils.requireUserId(), id));
    }

    @PostMapping("/notifications/read-all")
    public ResponseEntity<NotificationsSummaryResponse> markAllRead() {
        return ResponseEntity.ok(featuresService.markAllNotificationsRead(SecurityUtils.requireUserId()));
    }

    @GetMapping("/history")
    public ResponseEntity<List<WatchHistoryItemResponse>> getWatchHistory(
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(featuresService.getWatchHistory(SecurityUtils.requireUserId(), profileId));
    }

    @DeleteMapping("/history/{mediaId}")
    public ResponseEntity<Void> removeHistoryItem(
            @PathVariable String mediaId,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        featuresService.removeHistoryItem(SecurityUtils.requireUserId(), profileId, mediaId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/history")
    public ResponseEntity<Void> clearWatchHistory(
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        featuresService.clearWatchHistory(SecurityUtils.requireUserId(), profileId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/downloads")
    public ResponseEntity<List<DownloadItemResponse>> getDownloads() {
        return ResponseEntity.ok(featuresService.getDownloads(SecurityUtils.requireUserId()));
    }

    @PostMapping("/downloads/{mediaId}")
    public ResponseEntity<DownloadItemResponse> addDownload(
            @PathVariable String mediaId,
            @RequestBody(required = false) DownloadRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(featuresService.addDownload(SecurityUtils.requireUserId(), mediaId, request));
    }

    @DeleteMapping("/downloads/{mediaId}")
    public ResponseEntity<Void> removeDownload(@PathVariable String mediaId) {
        featuresService.removeDownload(SecurityUtils.requireUserId(), mediaId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/parental-controls")
    public ResponseEntity<ParentalControlResponse> getParentalControls() {
        return ResponseEntity.ok(featuresService.getParentalControls(SecurityUtils.requireUserId()));
    }

    @PutMapping("/parental-controls")
    public ResponseEntity<ParentalControlResponse> updateParentalControls(
            @RequestBody UpdateParentalControlRequest request) {
        return ResponseEntity.ok(featuresService.updateParentalControls(SecurityUtils.requireUserId(), request));
    }

    @PostMapping("/parental-controls/verify-pin")
    public ResponseEntity<Map<String, Boolean>> verifyParentalPin(
            @Valid @RequestBody VerifyPinRequest request) {
        return ResponseEntity.ok(featuresService.verifyParentalPin(SecurityUtils.requireUserId(), request));
    }

    @GetMapping("/support/pages")
    public ResponseEntity<List<SupportPageResponse>> getSupportPages() {
        return ResponseEntity.ok(featuresService.getSupportPages());
    }

    @GetMapping("/support/pages/{slug}")
    public ResponseEntity<SupportPageResponse> getSupportPage(@PathVariable String slug) {
        return ResponseEntity.ok(featuresService.getSupportPageBySlug(slug));
    }

    @GetMapping("/support/faq")
    public ResponseEntity<List<FaqItemResponse>> getFaq() {
        return ResponseEntity.ok(featuresService.getFaqItems());
    }

    @GetMapping("/support/tickets")
    public ResponseEntity<List<SupportTicketResponse>> getUserTickets() {
        return ResponseEntity.ok(featuresService.getUserTickets(SecurityUtils.requireUserId()));
    }

    @PostMapping("/support/tickets")
    public ResponseEntity<SupportTicketResponse> submitTicket(
            @Valid @RequestBody SupportTicketRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(featuresService.createSupportTicket(SecurityUtils.requireUserId(), request));
    }

    @PostMapping("/support/contact")
    public ResponseEntity<SupportTicketResponse> submitPublicContact(
            @Valid @RequestBody SupportTicketRequest request) {
        Long userId = SecurityUtils.optionalUserId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(featuresService.createSupportTicket(userId, request));
    }
}
