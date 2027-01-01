package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.NotificationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationPreferenceResponse {

    private NotificationType notificationType;
    private boolean inAppEnabled;
    private boolean pushEnabled;
}
