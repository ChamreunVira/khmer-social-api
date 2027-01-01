package com.kh.chamreunvira.springboot.model;

import com.kh.chamreunvira.springboot.enumz.NotificationType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "tbl_notification",
        indexes = {
                @Index(name = "idx_notification_recipient_created", columnList = "recipient_id, created_at"),
                @Index(name = "idx_notification_recipient_read", columnList = "recipient_id, is_read")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_notification_dedupe_key", columnNames = "dedupe_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false, referencedColumnName = "id")
    private User recipient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false, referencedColumnName = "id")
    private User actor;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 32)
    private NotificationType type;

    /**
     * Soft reference whose meaning depends on {@link #type}: post, comment,
     * friend request, conversation or user id.
     */
    @Column(name = "reference_id")
    private Long referenceId;

    @Column(name = "title", length = 255)
    private String title;

    @Column(name = "body", length = 1000)
    private String body;

    /**
     * Small JSON payload used by clients and push notifications. Never store
     * private post content or sensitive user data here.
     */
    @Column(name = "data", columnDefinition = "text")
    private String data;

    /**
     * Idempotency key for the event that produced this notification.
     */
    @Column(name = "dedupe_key", length = 255, unique = true)
    private String dedupeKey;

    @Column(name = "is_read", nullable = false)
    @Builder.Default
    private boolean isRead = false;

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
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
