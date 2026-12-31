package com.kh.chamreunvira.springboot.model;

import com.kh.chamreunvira.springboot.enumz.ListingCondition;
import com.kh.chamreunvira.springboot.enumz.ListingStatus;
import com.kh.chamreunvira.springboot.enumz.MarketplaceCategory;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "tbl_marketplace_listing",
        indexes = {
                @Index(name = "idx_marketplace_created_at", columnList = "created_at"),
                @Index(name = "idx_marketplace_category", columnList = "category"),
                @Index(name = "idx_marketplace_status", columnList = "status"),
                @Index(name = "idx_marketplace_seller", columnList = "seller_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketplaceListing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false, referencedColumnName = "id")
    private User seller;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 32)
    private MarketplaceCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_condition", nullable = false, length = 32)
    @Builder.Default
    private ListingCondition condition = ListingCondition.GOOD;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    @Builder.Default
    private ListingStatus status = ListingStatus.ACTIVE;

    @Column(name = "location", nullable = false, length = 150)
    private String location;

    @Column(name = "negotiable", nullable = false)
    @Builder.Default
    private boolean negotiable = false;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "tbl_marketplace_listing_image",
            joinColumns = @JoinColumn(name = "listing_id")
    )
    @Column(name = "image_url", nullable = false, length = 1000)
    @OrderColumn(name = "sort_order")
    @BatchSize(size = 50)
    @Builder.Default
    private List<String> images = new ArrayList<>();

    @Column(name = "view_count", nullable = false)
    @Builder.Default
    private long viewCount = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "sold_at")
    private Instant soldAt;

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
