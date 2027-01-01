package com.kh.chamreunvira.springboot.model;

import com.kh.chamreunvira.springboot.enumz.CallHistoryOutcome;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

@Entity
@Table(
        name = "tbl_call_history",
        indexes = {
                @Index(name = "idx_call_history_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_call_history_room", columnList = "call_room_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_call_history_room_user",
                        columnNames = {"call_room_id", "user_id"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "call_room_id", nullable = false, referencedColumnName = "id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private CallRoom callRoom;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, referencedColumnName = "id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 16)
    private CallHistoryOutcome outcome;

    @Column(name = "joined", nullable = false)
    @Builder.Default
    private boolean joined = false;

    @Column(name = "joined_at")
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    @Column(name = "duration_seconds", nullable = false)
    @Builder.Default
    private long durationSeconds = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
