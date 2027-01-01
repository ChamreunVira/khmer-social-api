package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallRealtimeEvent {

    private String eventType;
    private CallResponse call;
    private CallInvitationResponse invitation;
    private AuthorResponse actor;
    private String reason;
}
