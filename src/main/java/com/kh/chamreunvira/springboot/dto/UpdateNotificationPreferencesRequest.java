package com.kh.chamreunvira.springboot.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateNotificationPreferencesRequest {

    @NotEmpty(message = "At least one preference is required")
    @Valid
    private List<PreferenceItem> preferences;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PreferenceItem {

        @NotNull(message = "Notification type is required")
        private com.kh.chamreunvira.springboot.enumz.NotificationType notificationType;

        @NotNull(message = "inAppEnabled is required")
        private Boolean inAppEnabled;

        @NotNull(message = "pushEnabled is required")
        private Boolean pushEnabled;
    }
}
