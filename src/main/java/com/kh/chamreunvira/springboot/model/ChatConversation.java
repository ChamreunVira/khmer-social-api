package com.kh.chamreunvira.springboot.model;

import com.kh.chamreunvira.springboot.enumz.ChatConversationType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "tbl_chat_conversation",
        indexes = {
                @Index(name = "idx_chat_conversation_one", columnList = "participant_one_id"),
                @Index(name = "idx_chat_conversation_two", columnList = "participant_two_id"),
                @Index(name = "idx_chat_conversation_last_message", columnList = "last_message_at"),
                @Index(name = "idx_chat_conversation_listing", columnList = "listing_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Canonical unique key for the participant pair (plus listing, when applicable)
     * so a conversation cannot be duplicated by two users creating it at the same time.
     */
    @Column(name = "conversation_key", nullable = false, unique = true, length = 120)
    private String conversationKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 16)
    @Builder.Default
    private ChatConversationType type = ChatConversationType.DIRECT;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "participant_one_id", nullable = false, referencedColumnName = "id")
    private User participantOne;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "participant_two_id", nullable = false, referencedColumnName = "id")
    private User participantTwo;

    @Column(name = "name", length = 120)
    private String name;

    @OneToMany(mappedBy = "conversation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ChatConversationParticipant> participants = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id", referencedColumnName = "id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private MarketplaceListing listing;

    @Column(name = "last_message_preview", length = 255)
    private String lastMessagePreview;

    @Column(name = "last_message_at", nullable = false)
    private Instant lastMessageAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (lastMessageAt == null) {
            lastMessageAt = createdAt;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public boolean hasParticipant(Long userId) {
        if (userId == null) {
            return false;
        }
        if (type == ChatConversationType.GROUP && participants != null) {
            return participants.stream()
                    .anyMatch(participant -> participant.getUser() != null
                            && userId.equals(participant.getUser().getId()));
        }
        return (participantOne != null && participantOne.getId().equals(userId))
                || (participantTwo != null && participantTwo.getId().equals(userId));
    }

    public User getOtherParticipant(Long userId) {
        if (type == ChatConversationType.GROUP) {
            return null;
        }
        if (participantOne != null && participantOne.getId().equals(userId)) {
            return participantTwo;
        }
        return participantOne;
    }
}
