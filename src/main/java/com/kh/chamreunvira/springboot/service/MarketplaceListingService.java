package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.MarketplaceListingRequest;
import com.kh.chamreunvira.springboot.dto.MarketplaceListingResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.enumz.ListingCondition;
import com.kh.chamreunvira.springboot.enumz.ListingStatus;
import com.kh.chamreunvira.springboot.enumz.MarketplaceCategory;

import java.math.BigDecimal;

public interface MarketplaceListingService {

    MarketplaceListingResponse create(MarketplaceListingRequest request) throws Exception;

    PageResponse<MarketplaceListingResponse> getListings(
            int page,
            int size,
            String query,
            MarketplaceCategory category,
            ListingCondition condition,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            ListingStatus status,
            String sort
    );

    PageResponse<MarketplaceListingResponse> getMyListings(int page, int size, ListingStatus status);

    MarketplaceListingResponse getById(Long id);

    MarketplaceListingResponse update(Long id, MarketplaceListingRequest request) throws Exception;

    MarketplaceListingResponse updateStatus(Long id, ListingStatus status);

    void delete(Long id);
}
