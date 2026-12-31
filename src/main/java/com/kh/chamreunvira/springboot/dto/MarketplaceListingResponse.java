package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.ListingCondition;
import com.kh.chamreunvira.springboot.enumz.ListingStatus;
import com.kh.chamreunvira.springboot.enumz.MarketplaceCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketplaceListingResponse {

    private Long id;
    private String title;
    private String description;
    private BigDecimal price;
    private String currency;
    private MarketplaceCategory category;
    private ListingCondition condition;
    private ListingStatus status;
    private String location;
    private boolean negotiable;
    private List<String> images;
    private long viewCount;
    private AuthorResponse seller;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant soldAt;
}
