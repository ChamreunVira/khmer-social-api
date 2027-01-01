package com.kh.chamreunvira.springboot.controller;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import com.kh.chamreunvira.springboot.dto.NotificationPreferenceResponse;
import com.kh.chamreunvira.springboot.dto.UpdateNotificationPreferencesRequest;
import com.kh.chamreunvira.springboot.service.NotificationPreferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/notification-preferences")
@RequiredArgsConstructor
public class NotificationPreferenceController {

    private final NotificationPreferenceService preferenceService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<NotificationPreferenceResponse>>> getMyPreferences() {
        return ResponseEntity.ok(ApiResponse.success(
                "Notification preferences retrieved successfully.",
                preferenceService.getMyPreferences()
        ));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<List<NotificationPreferenceResponse>>> updateMyPreferences(
            @Valid @RequestBody UpdateNotificationPreferencesRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Notification preferences updated successfully.",
                preferenceService.updateMyPreferences(request)
        ));
    }
}
