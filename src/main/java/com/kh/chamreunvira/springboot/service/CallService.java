package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.CallDirectRequest;
import com.kh.chamreunvira.springboot.dto.CallGroupRequest;
import com.kh.chamreunvira.springboot.dto.CallHistoryResponse;
import com.kh.chamreunvira.springboot.dto.CallIncomingResponse;
import com.kh.chamreunvira.springboot.dto.CallInviteRequest;
import com.kh.chamreunvira.springboot.dto.CallResponse;
import com.kh.chamreunvira.springboot.dto.CallTokenResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;

import java.util.List;

public interface CallService {

    CallResponse startDirectCall(CallDirectRequest request);

    CallResponse createGroupCall(CallGroupRequest request);

    CallResponse getCall(Long callId);

    CallResponse acceptInvitation(Long callId);

    CallResponse rejectInvitation(Long callId);

    CallResponse cancelCall(Long callId);

    CallResponse leaveCall(Long callId);

    CallResponse endCall(Long callId);

    CallResponse inviteParticipants(Long callId, CallInviteRequest request);

    CallResponse removeParticipant(Long callId, Long participantUserId);

    List<CallIncomingResponse> getPendingInvitations();

    CallTokenResponse issueToken(Long callId);

    PageResponse<CallHistoryResponse> getHistory(int page, int size);

    void handleWebhook(String body, String authHeader);

    void cleanupExpiredCalls();
}
