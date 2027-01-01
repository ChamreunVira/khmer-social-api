package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = {"sender"})
    Page<ChatMessage> findByConversationIdOrderByCreatedAtDescIdDesc(Long conversationId, Pageable pageable);

    @EntityGraph(attributePaths = {"sender"})
    Optional<ChatMessage> findTopByConversationIdOrderByCreatedAtDescIdDesc(Long conversationId);

    long countByConversationIdAndSenderIdNotAndReadAtIsNull(Long conversationId, Long senderId);

    @Query("""
            SELECT COUNT(m) FROM ChatMessage m
            WHERE m.conversation.id IN (
                SELECT c.id FROM ChatConversation c
                WHERE c.participantOne.id = :userId
                   OR c.participantTwo.id = :userId
                   OR EXISTS (
                       SELECT 1 FROM ChatConversationParticipant p
                       WHERE p.conversation = c AND p.user.id = :userId
                   )
            )
              AND m.sender.id <> :userId
              AND m.readAt IS NULL
            """)
    long countUnreadByUserId(@Param("userId") Long userId);

    @Query("""
            SELECT m.id FROM ChatMessage m
            WHERE m.conversation.id = :conversationId
              AND m.sender.id <> :userId
              AND m.readAt IS NULL
            ORDER BY m.id ASC
            """)
    List<Long> findUnreadMessageIds(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE ChatMessage m
            SET m.readAt = :readAt
            WHERE m.conversation.id = :conversationId
              AND m.sender.id <> :userId
              AND m.readAt IS NULL
            """)
    int markConversationRead(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId,
            @Param("readAt") Instant readAt
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM ChatMessage m WHERE m.conversation.id = :conversationId")
    int deleteByConversationId(@Param("conversationId") Long conversationId);
}
