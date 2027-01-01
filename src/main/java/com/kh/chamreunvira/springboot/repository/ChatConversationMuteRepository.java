package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.ChatConversationMute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface ChatConversationMuteRepository extends JpaRepository<ChatConversationMute, Long> {

    Optional<ChatConversationMute> findByConversationIdAndUserId(Long conversationId, Long userId);

    boolean existsByConversationIdAndUserId(Long conversationId, Long userId);

    @Query("""
            SELECT m.conversation.id FROM ChatConversationMute m
            WHERE m.user.id = :userId
              AND m.conversation.id IN :conversationIds
            """)
    Set<Long> findMutedConversationIds(
            @Param("userId") Long userId,
            @Param("conversationIds") Collection<Long> conversationIds
    );

    void deleteByConversationIdAndUserId(Long conversationId, Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM ChatConversationMute m WHERE m.conversation.id = :conversationId")
    int deleteByConversationId(@Param("conversationId") Long conversationId);
}
