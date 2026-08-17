package com.annguyentien.task_management.notification.controller;

import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.notification.dto.response.EmailNotificationPageResponse;
import com.annguyentien.task_management.notification.dto.response.NotificationPageResponse;
import com.annguyentien.task_management.notification.dto.response.NotificationResponse;
import com.annguyentien.task_management.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<NotificationPageResponse>> getNotifications(
            @RequestParam(name = "is_read", required = false) Boolean isRead,
            @RequestParam(name = "start_at", required = false) String startAt,
            @RequestParam(name = "max_results", required = false) String maxResults
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Page returned.",
                notificationService.getNotifications(isRead, startAt, maxResults)
        ));
    }

    @PatchMapping("/notifications/{notification_id}/read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markNotificationRead(
            @PathVariable("notification_id") String notificationId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Notification marked as read.",
                notificationService.markNotificationRead(notificationId)
        ));
    }

    @GetMapping("/email-notifications")
    public ResponseEntity<ApiResponse<EmailNotificationPageResponse>> getEmailNotifications(
            @RequestParam(required = false) String status,
            @RequestParam(name = "start_at", required = false) String startAt,
            @RequestParam(name = "max_results", required = false) String maxResults
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Page returned.",
                notificationService.getEmailNotifications(status, startAt, maxResults)
        ));
    }
}
