package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.enumz.ListingCondition;
import com.kh.chamreunvira.springboot.enumz.ListingStatus;
import com.kh.chamreunvira.springboot.enumz.MarketplaceCategory;
import com.kh.chamreunvira.springboot.model.MarketplaceListing;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface MarketplaceListingRepository extends JpaRepository<MarketplaceListing, Long> {

    @EntityGraph(attributePaths = {"seller"})
    @Query("""
            SELECT l FROM MarketplaceListing l
            WHERE (:status IS NULL OR l.status = :status)
              AND (:category IS NULL OR l.category = :category)
              AND (:condition IS NULL OR l.condition = :condition)
              AND (:sellerId IS NULL OR l.seller.id = :sellerId)
              AND (:minPrice IS NULL OR l.price >= :minPrice)
              AND (:maxPrice IS NULL OR l.price <= :maxPrice)
              AND (
                :query IS NULL OR :query = '' OR
                LOWER(l.title) LIKE LOWER(CONCAT('%', :query, '%')) OR
                LOWER(l.description) LIKE LOWER(CONCAT('%', :query, '%')) OR
                LOWER(l.location) LIKE LOWER(CONCAT('%', :query, '%'))
              )
            """)
    Page<MarketplaceListing> searchListings(
            @Param("status") ListingStatus status,
            @Param("category") MarketplaceCategory category,
            @Param("condition") ListingCondition condition,
            @Param("sellerId") Long sellerId,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("query") String query,
            Pageable pageable
    );
}
