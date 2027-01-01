package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.ChatConversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatConversationRepository extends JpaRepository<ChatConversation, Long> {

    @EntityGraph(attributePaths = {"participantOne", "participantTwo", "listing"})
    Optional<ChatConversation> findByConversationKey(String conversationKey);

    @EntityGraph(attributePaths = {"participantOne", "participantTwo", "listing"})
    @Query("""
            SELECT c FROM ChatConversation c
            WHERE c.id = :conversationId
              AND (
                c.participantOne.id = :userId
                OR c.participantTwo.id = :userId
                OR EXISTS (
                    SELECT 1 FROM ChatConversationParticipant p
                    WHERE p.conversation = c AND p.user.id = :userId
                )
              )
            """)
    Optional<ChatConversation> findByIdForUser(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId
    );

    @EntityGraph(attributePaths = {"participantOne", "participantTwo", "listing"})
    @Query(
            value = """
                    SELECT c FROM ChatConversation c
                    WHERE c.participantOne.id = :userId
                       OR c.participantTwo.id = :userId
                       OR EXISTS (
                           SELECT 1 FROM ChatConversationParticipant p
                           WHERE p.conversation = c AND p.user.id = :userId
                       )
                    """,
            countQuery = """
                    SELECT COUNT(c) FROM ChatConversation c
                    WHERE c.participantOne.id = :userId
                       OR c.participantTwo.id = :userId
                       OR EXISTS (
                           SELECT 1 FROM ChatConversationParticipant p
                           WHERE p.conversation = c AND p.user.id = :userId
                       )
                    """
    )
    Page<ChatConversation> findByUserId(@Param("userId") Long userId, Pageable pageable);

    @EntityGraph(attributePaths = {"participantOne", "participantTwo"})
    @Query("""
            SELECT c FROM ChatConversation c
            WHERE c.participantOne.id = :userId
               OR c.participantTwo.id = :userId
               OR EXISTS (
                   SELECT 1 FROM ChatConversationParticipant p
                   WHERE p.conversation = c AND p.user.id = :userId
               )
            """)
    List<ChatConversation> findAllByUserId(@Param("userId") Long userId);
}
