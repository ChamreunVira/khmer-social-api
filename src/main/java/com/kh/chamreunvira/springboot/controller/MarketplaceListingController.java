package com.kh.chamreunvira.springboot.controller;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import com.kh.chamreunvira.springboot.dto.MarketplaceListingRequest;
import com.kh.chamreunvira.springboot.dto.MarketplaceListingResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.enumz.ListingCondition;
import com.kh.chamreunvira.springboot.enumz.ListingStatus;
import com.kh.chamreunvira.springboot.enumz.MarketplaceCategory;
import com.kh.chamreunvira.springboot.service.MarketplaceListingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/marketplace")
@RequiredArgsConstructor
public class MarketplaceListingController {

    private final MarketplaceListingService marketplaceListingService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<MarketplaceListingResponse>> createListing(
            @Valid @ModelAttribute MarketplaceListingRequest request
    ) throws Exception {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Listing created successfully.",
                marketplaceListingService.create(request)
        ));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<MarketplaceListingResponse>>> getListings(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) MarketplaceCategory category,
            @RequestParam(required = false) ListingCondition condition,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) ListingStatus status,
            @RequestParam(required = false) String sort
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Listings retrieved successfully.",
                marketplaceListingService.getListings(
                        page, size, q, category, condition, minPrice, maxPrice, status, sort
                )
        ));
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<PageResponse<MarketplaceListingResponse>>> getMyListings(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) ListingStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Your listings retrieved successfully.",
                marketplaceListingService.getMyListings(page, size, status)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<MarketplaceListingResponse>> getListingById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Listing retrieved successfully.",
                marketplaceListingService.getById(id)
        ));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<MarketplaceListingResponse>> updateListing(
            @PathVariable Long id,
            @Valid @ModelAttribute MarketplaceListingRequest request
    ) throws Exception {
        return ResponseEntity.ok(ApiResponse.success(
                "Listing updated successfully.",
                marketplaceListingService.update(id, request)
        ));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<MarketplaceListingResponse>> updateListingStatus(
            @PathVariable Long id,
            @RequestParam ListingStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Listing status updated successfully.",
                marketplaceListingService.updateStatus(id, status)
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteListing(@PathVariable Long id) {
        marketplaceListingService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Listing deleted successfully."));
    }
}
