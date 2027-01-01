package com.kh.chamreunvira.springboot.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Per-user, per-conversation mute state. A row means the user has muted
 * notifications for that conversation.
 */
@Entity
@Table(
        name = "tbl_chat_conversation_mute",
        indexes = {
                @Index(name = "idx_chat_mute_conversation", columnList = "conversation_id"),
                @Index(name = "idx_chat_mute_user", columnList = "user_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_chat_mute_conversation_user",
                        columnNames = {"conversation_id", "user_id"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatConversationMute {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false, referencedColumnName = "id")
    private ChatConversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, referencedColumnName = "id")
    private User user;

    @Column(name = "muted_at", nullable = false, updatable = false)
    private Instant mutedAt;

    @PrePersist
    void onCreate() {
        if (mutedAt == null) {
            mutedAt = Instant.now();
        }
    }
}
