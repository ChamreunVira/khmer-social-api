package com.kh.chamreunvira.springboot.model;

import com.kh.chamreunvira.springboot.enumz.CallMediaType;
import com.kh.chamreunvira.springboot.enumz.CallRoomStatus;
import com.kh.chamreunvira.springboot.enumz.CallRoomType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "tbl_call_room",
        indexes = {
                @Index(name = "idx_call_room_name", columnList = "room_name"),
                @Index(name = "idx_call_room_status", columnList = "status"),
                @Index(name = "idx_call_room_host", columnList = "host_id"),
                @Index(name = "idx_call_room_created", columnList = "created_at")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_call_room_name", columnNames = "room_name")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_name", nullable = false, length = 120)
    private String roomName;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 16)
    @Builder.Default
    private CallRoomType type = CallRoomType.DIRECT;

    @Enumerated(EnumType.STRING)
    @Column(name = "call_type", nullable = false, length = 16)
    @Builder.Default
    private CallMediaType callType = CallMediaType.VIDEO;

    @Column(name = "title", length = 120)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    @Builder.Default
    private CallRoomStatus status = CallRoomStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "host_id", nullable = false, referencedColumnName = "id")
    private User host;

    @Column(name = "max_participants", nullable = false)
    private Integer maxParticipants;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "end_reason", length = 120)
    private String endReason;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
