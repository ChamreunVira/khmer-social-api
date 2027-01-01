package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatReadReceiptEvent {

    @Builder.Default
    private String eventType = "READ_RECEIPT";

    private Long conversationId;
    private Long readerId;
    private Instant readAt;
    private List<Long> messageIds;
}
