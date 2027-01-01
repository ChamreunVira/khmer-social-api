package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.NotificationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Internal command describing a notification to be created. Keeping it in a
 * single object makes idempotency and preference handling consistent across
 * every event source.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationCommand {

    private Long recipientId;
    private Long actorId;
    private NotificationType type;
    private Long referenceId;
    private String title;
    private String body;
    private Map<String, Object> data;
    private String dedupeKey;
}
