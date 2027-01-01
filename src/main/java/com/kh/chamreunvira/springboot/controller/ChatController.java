package com.kh.chamreunvira.springboot.controller;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import com.kh.chamreunvira.springboot.dto.ChatConversationRequest;
import com.kh.chamreunvira.springboot.dto.ChatConversationResponse;
import com.kh.chamreunvira.springboot.dto.ChatMessageRequest;
import com.kh.chamreunvira.springboot.dto.ChatMessageResponse;
import com.kh.chamreunvira.springboot.dto.ChatMuteRequest;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.dto.UnreadCountResponse;
import com.kh.chamreunvira.springboot.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/chats")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping(
            value = "/conversations",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ApiResponse<ChatConversationResponse>> openConversation(
            @Valid @RequestBody ChatConversationRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Conversation retrieved successfully.",
                chatService.openConversation(request)
        ));
    }

    /** Convenience endpoint for customers starting a chat about a marketplace listing. */
    @PostMapping("/conversations/listing/{listingId}")
    public ResponseEntity<ApiResponse<ChatConversationResponse>> openListingConversation(
            @PathVariable Long listingId
    ) {
        ChatConversationRequest request = ChatConversationRequest.builder()
                .listingId(listingId)
                .build();
        return ResponseEntity.ok(ApiResponse.success(
                "Conversation retrieved successfully.",
                chatService.openConversation(request)
        ));
    }

    @GetMapping("/conversations")
    public ResponseEntity<ApiResponse<PageResponse<ChatConversationResponse>>> getMyConversations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Conversations retrieved successfully.",
                chatService.getMyConversations(page, size)
        ));
    }

    @GetMapping("/conversations/{id}")
    public ResponseEntity<ApiResponse<ChatConversationResponse>> getConversation(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Conversation retrieved successfully.",
                chatService.getConversation(id)
        ));
    }

    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteConversation(@PathVariable Long id) {
        chatService.deleteConversation(id);
        return ResponseEntity.ok(ApiResponse.success("Conversation deleted successfully."));
    }

    @GetMapping("/conversations/{id}/messages")
    public ResponseEntity<ApiResponse<PageResponse<ChatMessageResponse>>> getMessages(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Messages retrieved successfully.",
                chatService.getMessages(id, page, size)
        ));
    }

    @PostMapping(
            value = "/conversations/{id}/messages",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ApiResponse<ChatMessageResponse>> sendMessage(
            @PathVariable Long id,
            @Valid @RequestBody ChatMessageRequest request
    ) throws Exception {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Message sent successfully.",
                chatService.sendMessage(id, request.getContent(), null)
        ));
    }

    @PostMapping(
            value = "/conversations/{id}/messages",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ApiResponse<ChatMessageResponse>> sendMessageWithAttachment(
            @PathVariable Long id,
            @RequestParam(required = false) String content,
            @RequestPart(value = "attachment", required = false) MultipartFile attachment
    ) throws Exception {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Message sent successfully.",
                chatService.sendMessage(id, content, attachment)
        ));
    }

    @PatchMapping("/conversations/{id}/read")
    public ResponseEntity<ApiResponse<Integer>> markConversationRead(@PathVariable Long id) {
        int updated = chatService.markConversationRead(id);
        return ResponseEntity.ok(ApiResponse.success(
                "Conversation marked as read.",
                updated
        ));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<UnreadCountResponse>> getUnreadCount() {
        return ResponseEntity.ok(ApiResponse.success(
                "Unread chat message count retrieved successfully.",
                new UnreadCountResponse(chatService.getMyUnreadCount())
        ));
    }

    @RequestMapping(
            value = "/conversations/{id}/mute",
            method = {RequestMethod.PUT, RequestMethod.PATCH}
    )
    public ResponseEntity<ApiResponse<ChatConversationResponse>> setConversationMuted(
            @PathVariable Long id,
            @RequestBody(required = false) ChatMuteRequest request
    ) {
        boolean muted = request == null || request.getMuted() == null || request.getMuted();
        return ResponseEntity.ok(ApiResponse.success(
                muted ? "Conversation muted." : "Conversation unmuted.",
                chatService.setConversationMuted(id, muted)
        ));
    }

    @DeleteMapping("/conversations/{id}/mute")
    public ResponseEntity<ApiResponse<ChatConversationResponse>> unmuteConversation(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Conversation unmuted.",
                chatService.setConversationMuted(id, false)
        ));
    }

    @PutMapping("/conversations/{id}/active")
    public ResponseEntity<ApiResponse<Void>> setActiveConversation(@PathVariable Long id) {
        chatService.setActiveConversation(id);
        return ResponseEntity.ok(ApiResponse.success("Active conversation updated."));
    }

    @DeleteMapping("/conversations/{id}/active")
    public ResponseEntity<ApiResponse<Void>> clearActiveConversation(@PathVariable Long id) {
        chatService.clearActiveConversation(id);
        return ResponseEntity.ok(ApiResponse.success("Active conversation cleared."));
    }
}
