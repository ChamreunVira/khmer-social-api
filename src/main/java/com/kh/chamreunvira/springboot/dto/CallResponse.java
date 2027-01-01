package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.CallMediaType;
import com.kh.chamreunvira.springboot.enumz.CallParticipantRole;
import com.kh.chamreunvira.springboot.enumz.CallParticipantStatus;
import com.kh.chamreunvira.springboot.enumz.CallRoomStatus;
import com.kh.chamreunvira.springboot.enumz.CallRoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallResponse {

    private Long id;
    private String roomName;
    private CallRoomType type;
    private CallMediaType callType;
    private String title;
    private CallRoomStatus status;
    private AuthorResponse host;
    private List<CallParticipantResponse> participants;
    private Integer maxParticipants;
    private CallParticipantRole myRole;
    private CallParticipantStatus myStatus;
    private boolean canJoin;
    private boolean canEnd;
    private boolean canCancel;
    private boolean canInvite;
    private Instant createdAt;
    private Instant endedAt;
    private String endReason;
}
