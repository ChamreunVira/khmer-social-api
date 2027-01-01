package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.CallHistoryOutcome;
import com.kh.chamreunvira.springboot.enumz.CallMediaType;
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
public class CallHistoryResponse {

    private Long id;
    private Long callId;
    private String roomName;
    private CallRoomType type;
    private CallMediaType callType;
    private String title;
    private AuthorResponse host;
    private List<AuthorResponse> participants;
    private CallHistoryOutcome outcome;
    private boolean joined;
    private Instant joinedAt;
    private Instant leftAt;
    private long durationSeconds;
    private Instant endedAt;
    private Instant createdAt;
}
