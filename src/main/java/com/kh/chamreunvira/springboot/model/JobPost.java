package com.kh.chamreunvira.springboot.model;

import com.kh.chamreunvira.springboot.enumz.JobType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "tbl_job_post",
        indexes = {
                @Index(name = "idx_job_post_created_at", columnList = "created_at"),
                @Index(name = "idx_job_post_type", columnList = "job_type"),
                @Index(name = "idx_job_post_author", columnList = "user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobPost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, referencedColumnName = "id")
    private User author;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "company_name", nullable = false, length = 120)
    private String companyName;

    @Column(name = "company_logo", length = 1000)
    private String companyLogo;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 32)
    @Builder.Default
    private JobType jobType = JobType.FULL_TIME;

    @Column(name = "location", nullable = false, length = 150)
    private String location;

    @Column(name = "salary", length = 100)
    private String salary;

    @Column(name = "experience", length = 100)
    private String experience;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "requirements", columnDefinition = "TEXT")
    private String requirements;

    @Column(name = "contact_email", length = 120)
    private String contactEmail;

    @Column(name = "contact_phone", length = 50)
    private String contactPhone;

    @Column(name = "contact_link", length = 300)
    private String contactLink;

    @Column(name = "deadline")
    private LocalDate deadline;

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
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
