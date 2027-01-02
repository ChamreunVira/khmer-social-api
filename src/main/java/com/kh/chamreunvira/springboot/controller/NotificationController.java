package com.kh.chamreunvira.springboot.controller;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import com.kh.chamreunvira.springboot.dto.DeviceTokenRequest;
import com.kh.chamreunvira.springboot.dto.NotificationResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.dto.PushPublicKeyResponse;
import com.kh.chamreunvira.springboot.dto.PushSubscriptionRequest;
import com.kh.chamreunvira.springboot.dto.UnreadCountResponse;
import com.kh.chamreunvira.springboot.dto.UnregisterDeviceTokenRequest;
import com.kh.chamreunvira.springboot.dto.UnsubscribePushRequest;
import com.kh.chamreunvira.springboot.service.DeviceTokenService;
import com.kh.chamreunvira.springboot.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final DeviceTokenService deviceTokenService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> getMyNotifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Notifications retrieved successfully.",
                notificationService.getMyNotifications(page, size)
        ));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<UnreadCountResponse>> getUnreadCount() {
        long count = notificationService.getMyUnreadCount();
        return ResponseEntity.ok(ApiResponse.success(
                "Unread notification count retrieved successfully.",
                new UnreadCountResponse(count)
        ));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Notification marked as read.",
                notificationService.markAsRead(id)
        ));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<ApiResponse<Integer>> markAllAsRead() {
        int updated = notificationService.markAllAsRead();
        return ResponseEntity.ok(ApiResponse.success(
                "All notifications marked as read.",
                updated
        ));
    }

    @GetMapping("/push/public-key")
    public ResponseEntity<ApiResponse<PushPublicKeyResponse>> getPushPublicKey() {
        return ResponseEntity.ok(ApiResponse.success(
                "Push configuration retrieved successfully.",
                notificationService.getPushPublicKey()
        ));
    }

    @PostMapping("/push/subscribe")
    public ResponseEntity<ApiResponse<Void>> subscribePush(
            @Valid @RequestBody PushSubscriptionRequest request
    ) {
        notificationService.subscribePush(request);
        return ResponseEntity.ok(ApiResponse.success("Push subscription saved."));
    }

    @DeleteMapping("/push/unsubscribe")
    public ResponseEntity<ApiResponse<Void>> unsubscribePush(
            @Valid @RequestBody UnsubscribePushRequest request
    ) {
        notificationService.unsubscribePush(request.getEndpoint());
        return ResponseEntity.ok(ApiResponse.success("Push subscription removed."));
    }

    @PostMapping("/device-tokens")
    public ResponseEntity<ApiResponse<Void>> registerDeviceToken(
            @Valid @RequestBody DeviceTokenRequest request
    ) {
        deviceTokenService.registerToken(request);
        return ResponseEntity.ok(ApiResponse.success("Device token registered."));
    }

    @DeleteMapping("/device-tokens")
    public ResponseEntity<ApiResponse<Void>> unregisterDeviceToken(
            @Valid @RequestBody UnregisterDeviceTokenRequest request
    ) {
        deviceTokenService.unregisterToken(request.getToken());
        return ResponseEntity.ok(ApiResponse.success("Device token removed."));
    }
}
