package com.mednexus.healthcare.notification;

import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<List<Notification>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(notificationService.listMyNotifications(principal.getUserId()));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(Map.of("unreadCount", notificationService.unreadCount(principal.getUserId())));
    }

    @PatchMapping("/{id}/read")
    public ApiResponse<Void> markRead(@PathVariable UUID id, @AuthenticationPrincipal UserPrincipal principal) {
        notificationService.markRead(id, principal);
        return ApiResponse.ok("Notification marked as read", null);
    }
}
