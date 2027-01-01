package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.CallInvitationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallInvitationResponse {

    private Long id;
    private Long callId;
    private AuthorResponse inviter;
    private AuthorResponse invitee;
    private CallInvitationStatus status;
    private Instant expiresAt;
    private Instant createdAt;
    private Instant respondedAt;
}
