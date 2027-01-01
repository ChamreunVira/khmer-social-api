package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.CallParticipantRole;
import com.kh.chamreunvira.springboot.enumz.CallParticipantStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallParticipantResponse {

    private Long userId;
    private String username;
    private String nickname;
    private String profile;
    private boolean verified;
    private CallParticipantRole role;
    private CallParticipantStatus status;
    private Instant invitedAt;
    private Instant joinedAt;
    private Instant leftAt;
}
