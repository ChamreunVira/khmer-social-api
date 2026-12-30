package com.kh.chamreunvira.springboot.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_story")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Story {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, referencedColumnName = "id")
    private User user;

    @Column(name = "type", length = 20, nullable = false)
    private String type; // "image" or "text"

    @Column(name = "media_url", length = 2000)
    private String mediaUrl;

    @Column(name = "caption", length = 300)
    private String caption;

    @Column(name = "bg_color", length = 30)
    private String bgColor;

    @Column(name = "audio_url", length = 2000)
    private String audioUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.expiresAt == null) {
            this.expiresAt = this.createdAt.plusHours(24);
        }
    }
}
