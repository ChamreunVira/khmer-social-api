package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.ChatConversationParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatConversationParticipantRepository extends JpaRepository<ChatConversationParticipant, Long> {

    List<ChatConversationParticipant> findByConversationId(Long conversationId);

    List<ChatConversationParticipant> findByConversationIdAndUserIdNot(Long conversationId, Long userId);

    void deleteByConversationId(Long conversationId);
}
