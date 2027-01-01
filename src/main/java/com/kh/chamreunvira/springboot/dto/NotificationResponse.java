package com.kh.chamreunvira.springboot.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kh.chamreunvira.springboot.enumz.NotificationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationResponse {

    private Long id;
    private AuthorResponse actor;
    private NotificationType type;
    private Long referenceId;
    private String title;
    private String body;
    private Map<String, Object> data;
    @JsonProperty("isRead")
    private boolean read;
    private Instant createdAt;
}
