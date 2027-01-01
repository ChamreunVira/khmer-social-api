package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.ChatConversationRequest;
import com.kh.chamreunvira.springboot.dto.ChatConversationResponse;
import com.kh.chamreunvira.springboot.dto.ChatMessageResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import org.springframework.web.multipart.MultipartFile;

public interface ChatService {

    ChatConversationResponse openConversation(ChatConversationRequest request);

    PageResponse<ChatConversationResponse> getMyConversations(int page, int size);

    ChatConversationResponse getConversation(Long conversationId);

    void deleteConversation(Long conversationId);

    PageResponse<ChatMessageResponse> getMessages(Long conversationId, int page, int size);

    ChatMessageResponse sendMessage(Long conversationId, String content, MultipartFile attachment) throws Exception;

    int markConversationRead(Long conversationId);

    long getMyUnreadCount();

    ChatConversationResponse setConversationMuted(Long conversationId, boolean muted);

    void setActiveConversation(Long conversationId);

    void clearActiveConversation(Long conversationId);
}
