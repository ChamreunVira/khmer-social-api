package com.kh.chamreunvira.springboot.controller;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import com.kh.chamreunvira.springboot.dto.CallDirectRequest;
import com.kh.chamreunvira.springboot.dto.CallGroupRequest;
import com.kh.chamreunvira.springboot.dto.CallHistoryResponse;
import com.kh.chamreunvira.springboot.dto.CallIncomingResponse;
import com.kh.chamreunvira.springboot.dto.CallInviteRequest;
import com.kh.chamreunvira.springboot.dto.CallResponse;
import com.kh.chamreunvira.springboot.dto.CallTokenResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.service.CallService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/calls")
@RequiredArgsConstructor
public class CallController {

    private final CallService callService;

    @PostMapping("/direct")
    public ResponseEntity<ApiResponse<CallResponse>> startDirectCall(
            @Valid @RequestBody CallDirectRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Call started successfully.",
                callService.startDirectCall(request)
        ));
    }

    @PostMapping("/groups")
    public ResponseEntity<ApiResponse<CallResponse>> createGroupCall(
            @Valid @RequestBody CallGroupRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Group call created successfully.",
                callService.createGroupCall(request)
        ));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<PageResponse<CallHistoryResponse>>> getHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Call history retrieved successfully.",
                callService.getHistory(page, size)
        ));
    }

    @GetMapping("/invitations/pending")
    public ResponseEntity<ApiResponse<List<CallIncomingResponse>>> getPendingInvitations() {
        return ResponseEntity.ok(ApiResponse.success(
                "Pending call invitations retrieved successfully.",
                callService.getPendingInvitations()
        ));
    }

    @GetMapping("/{callId}")
    public ResponseEntity<ApiResponse<CallResponse>> getCall(@PathVariable Long callId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Call retrieved successfully.",
                callService.getCall(callId)
        ));
    }

    @PostMapping("/{callId}/token")
    public ResponseEntity<ApiResponse<CallTokenResponse>> issueToken(@PathVariable Long callId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Call token issued successfully.",
                callService.issueToken(callId)
        ));
    }

    @PostMapping("/{callId}/accept")
    public ResponseEntity<ApiResponse<CallResponse>> acceptInvitation(@PathVariable Long callId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Call accepted.",
                callService.acceptInvitation(callId)
        ));
    }

    @PostMapping("/{callId}/reject")
    public ResponseEntity<ApiResponse<CallResponse>> rejectInvitation(@PathVariable Long callId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Call rejected.",
                callService.rejectInvitation(callId)
        ));
    }

    @PostMapping("/{callId}/cancel")
    public ResponseEntity<ApiResponse<CallResponse>> cancelCall(@PathVariable Long callId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Call cancelled.",
                callService.cancelCall(callId)
        ));
    }

    @PostMapping("/{callId}/leave")
    public ResponseEntity<ApiResponse<CallResponse>> leaveCall(@PathVariable Long callId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Left the call.",
                callService.leaveCall(callId)
        ));
    }

    @PostMapping("/{callId}/end")
    public ResponseEntity<ApiResponse<CallResponse>> endCall(@PathVariable Long callId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Call ended.",
                callService.endCall(callId)
        ));
    }

    @PostMapping("/{callId}/invite")
    public ResponseEntity<ApiResponse<CallResponse>> inviteParticipants(
            @PathVariable Long callId,
            @Valid @RequestBody CallInviteRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Invitations sent.",
                callService.inviteParticipants(callId, request)
        ));
    }

    @PostMapping("/{callId}/participants/{userId}/remove")
    public ResponseEntity<ApiResponse<CallResponse>> removeParticipant(
            @PathVariable Long callId,
            @PathVariable Long userId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Participant removed.",
                callService.removeParticipant(callId, userId)
        ));
    }

    /**
     * LiveKit Server Webhook receiver. Authenticated by the LiveKit signature
     * in the Authorization header, not by the app JWT.
     */
    @PostMapping(value = "/livekit/webhook", consumes = MediaType.ALL_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<Void>> liveKitWebhook(
            @RequestBody String body,
            @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        callService.handleWebhook(body, authHeader);
        return ResponseEntity.ok(ApiResponse.success("Webhook processed."));
    }
}
