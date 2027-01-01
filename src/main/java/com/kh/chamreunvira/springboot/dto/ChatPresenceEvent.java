package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatPresenceEvent {

    @Builder.Default
    private String eventType = "PRESENCE";

    private Long userId;
    private boolean online;
    private Instant lastSeenAt;
}
