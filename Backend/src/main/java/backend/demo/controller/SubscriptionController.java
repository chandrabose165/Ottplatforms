package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.SubscriptionDtos.*;
import backend.demo.service.UserActivityService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class SubscriptionController {

    private final UserActivityService activityService;

    public SubscriptionController(UserActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping("/plans")
    public ResponseEntity<List<PlanResponse>> getPlans() {
        return ResponseEntity.ok(activityService.getPlans());
    }

    @GetMapping("/subscriptions/current")
    public ResponseEntity<ActiveSubscriptionResponse> getCurrentSubscription() {
        ActiveSubscriptionResponse active = activityService.getCurrentSubscription(SecurityUtils.requireUserId());
        if (active == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(active);
    }

    @PostMapping("/subscriptions/activate")
    public ResponseEntity<ActiveSubscriptionResponse> activateSubscription(
            @Valid @RequestBody ActivateSubscriptionRequest request) {
        return ResponseEntity.ok(activityService.activateSubscription(SecurityUtils.requireUserId(), request));
    }
}
