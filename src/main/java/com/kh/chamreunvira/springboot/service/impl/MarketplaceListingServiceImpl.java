package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.AuthorResponse;
import com.kh.chamreunvira.springboot.dto.MarketplaceListingRequest;
import com.kh.chamreunvira.springboot.dto.MarketplaceListingResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.enumz.ListingCondition;
import com.kh.chamreunvira.springboot.enumz.ListingStatus;
import com.kh.chamreunvira.springboot.enumz.MarketplaceCategory;
import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.MarketplaceListing;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.MarketplaceListingRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.MarketplaceListingService;
import com.kh.chamreunvira.springboot.service.StorageService;
import com.kh.chamreunvira.springboot.utils.UploadValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class MarketplaceListingServiceImpl implements MarketplaceListingService {

    private static final int MAX_IMAGES = 6;
    private static final String DEFAULT_CURRENCY = "USD";

    private final MarketplaceListingRepository marketplaceListingRepository;
    private final AuthService authService;
    private final StorageService storageService;
    private final UploadValidator uploadValidator;

    @Override
    @Transactional
    public MarketplaceListingResponse create(MarketplaceListingRequest request) throws Exception {
        User currentUser = authService.getCurrentUser();

        List<MultipartFile> files = nonEmptyFiles(request.getImageFiles());
        if (files.isEmpty()) {
            throw new CustomMessageException("Please upload at least one photo for your listing.", HttpStatus.BAD_REQUEST.value());
        }
        if (files.size() > MAX_IMAGES) {
            throw new CustomMessageException("You can upload up to " + MAX_IMAGES + " photos per listing.", HttpStatus.BAD_REQUEST.value());
        }

        List<String> images = uploadImages(files);

        MarketplaceListing listing = MarketplaceListing.builder()
                .seller(currentUser)
                .title(request.getTitle().trim())
                .description(request.getDescription().trim())
                .price(request.getPrice())
                .currency(normalizeCurrency(request.getCurrency()))
                .category(request.getCategory())
                .condition(request.getCondition() != null ? request.getCondition() : ListingCondition.GOOD)
                .status(ListingStatus.ACTIVE)
                .location(request.getLocation().trim())
                .negotiable(Boolean.TRUE.equals(request.getNegotiable()))
                .images(images)
                .build();

        return toResponse(marketplaceListingRepository.save(listing));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MarketplaceListingResponse> getListings(
            int page,
            int size,
            String query,
            MarketplaceCategory category,
            ListingCondition condition,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            ListingStatus status,
            String sort
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        ListingStatus effectiveStatus = status != null ? status : ListingStatus.ACTIVE;

        Page<MarketplaceListing> result = marketplaceListingRepository.searchListings(
                effectiveStatus,
                category,
                condition,
                null,
                minPrice,
                maxPrice,
                trimToNull(query),
                PageRequest.of(safePage, safeSize, resolveSort(sort))
        );

        return toPageResponse(result);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MarketplaceListingResponse> getMyListings(int page, int size, ListingStatus status) {
        User currentUser = authService.getCurrentUser();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));

        Page<MarketplaceListing> result = marketplaceListingRepository.searchListings(
                status,
                null,
                null,
                currentUser.getId(),
                null,
                null,
                null,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt", "id"))
        );

        return toPageResponse(result);
    }

    @Override
    @Transactional
    public MarketplaceListingResponse getById(Long id) {
        MarketplaceListing listing = marketplaceListingRepository.findById(id)
                .orElseThrow(() -> new CustomMessageException("Listing not found.", HttpStatus.NOT_FOUND.value()));
        listing.setViewCount(listing.getViewCount() + 1);
        return toResponse(marketplaceListingRepository.save(listing));
    }

    @Override
    @Transactional
    public MarketplaceListingResponse update(Long id, MarketplaceListingRequest request) throws Exception {
        User currentUser = authService.getCurrentUser();
        MarketplaceListing listing = marketplaceListingRepository.findById(id)
                .orElseThrow(() -> new CustomMessageException("Listing not found.", HttpStatus.NOT_FOUND.value()));

        if (!listing.getSeller().getId().equals(currentUser.getId())) {
            throw new CustomMessageException("You do not have permission to edit this listing.", HttpStatus.FORBIDDEN.value());
        }

        List<String> existingImages = new ArrayList<>(listing.getImages());
        List<String> keptImages = new ArrayList<>();
        if (Boolean.TRUE.equals(request.getRemoveImages())) {
            // Explicit flag to clear all existing images (new ones still required below).
            keptImages = new ArrayList<>();
        } else if (request.getKeptImages() != null) {
            for (String url : request.getKeptImages()) {
                if (url != null && !url.isBlank() && existingImages.contains(url) && !keptImages.contains(url)) {
                    keptImages.add(url);
                }
            }
        } else {
            keptImages.addAll(existingImages);
        }

        List<MultipartFile> newFiles = nonEmptyFiles(request.getImageFiles());
        int totalImages = keptImages.size() + newFiles.size();
        if (totalImages == 0) {
            throw new CustomMessageException("Please keep or upload at least one photo for your listing.", HttpStatus.BAD_REQUEST.value());
        }
        if (totalImages > MAX_IMAGES) {
            throw new CustomMessageException("You can upload up to " + MAX_IMAGES + " photos per listing.", HttpStatus.BAD_REQUEST.value());
        }

        // Validate all new files before uploading any to avoid partial uploads on invalid input.
        for (MultipartFile file : newFiles) {
            uploadValidator.validate(file, UploadCategory.MARKETPLACE_IMAGE);
        }

        List<String> updatedImages = new ArrayList<>(keptImages);
        updatedImages.addAll(uploadImages(newFiles));

        listing.setTitle(request.getTitle().trim());
        listing.setDescription(request.getDescription().trim());
        listing.setPrice(request.getPrice());
        listing.setCurrency(normalizeCurrency(request.getCurrency()));
        listing.setCategory(request.getCategory());
        listing.setCondition(request.getCondition() != null ? request.getCondition() : listing.getCondition());
        listing.setLocation(request.getLocation().trim());
        listing.setNegotiable(Boolean.TRUE.equals(request.getNegotiable()));
        listing.getImages().clear();
        listing.getImages().addAll(updatedImages);

        return toResponse(marketplaceListingRepository.save(listing));
    }

    @Override
    @Transactional
    public MarketplaceListingResponse updateStatus(Long id, ListingStatus status) {
        User currentUser = authService.getCurrentUser();
        MarketplaceListing listing = marketplaceListingRepository.findById(id)
                .orElseThrow(() -> new CustomMessageException("Listing not found.", HttpStatus.NOT_FOUND.value()));

        if (!listing.getSeller().getId().equals(currentUser.getId())) {
            throw new CustomMessageException("You do not have permission to update this listing.", HttpStatus.FORBIDDEN.value());
        }
        if (status == null) {
            throw new CustomMessageException("Status is required.", HttpStatus.BAD_REQUEST.value());
        }

        listing.setStatus(status);
        if (status == ListingStatus.SOLD) {
            listing.setSoldAt(Instant.now());
        } else {
            listing.setSoldAt(null);
        }
        return toResponse(marketplaceListingRepository.save(listing));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        User currentUser = authService.getCurrentUser();
        MarketplaceListing listing = marketplaceListingRepository.findById(id)
                .orElseThrow(() -> new CustomMessageException("Listing not found.", HttpStatus.NOT_FOUND.value()));

        if (!listing.getSeller().getId().equals(currentUser.getId())) {
            throw new CustomMessageException("You do not have permission to delete this listing.", HttpStatus.FORBIDDEN.value());
        }

        marketplaceListingRepository.delete(listing);
    }

    private List<MultipartFile> nonEmptyFiles(List<MultipartFile> files) {
        if (files == null) {
            return new ArrayList<>();
        }
        return files.stream()
                .filter(Objects::nonNull)
                .filter(file -> !file.isEmpty())
                .toList();
    }

    private List<String> uploadImages(List<MultipartFile> files) throws Exception {
        List<String> urls = new ArrayList<>();
        for (MultipartFile file : files) {
            uploadValidator.validate(file, UploadCategory.MARKETPLACE_IMAGE);
            urls.add(storageService.upload(file, UploadCategory.MARKETPLACE_IMAGE));
        }
        return urls;
    }

    private String normalizeCurrency(String currency) {
        String trimmed = trimToNull(currency);
        if (trimmed == null) {
            return DEFAULT_CURRENCY;
        }
        String upper = trimmed.toUpperCase();
        return upper.length() > 10 ? upper.substring(0, 10) : upper;
    }

    private Sort resolveSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt", "id");
        }
        return switch (sort.trim().toLowerCase()) {
            case "price_asc" -> Sort.by(Sort.Direction.ASC, "price", "id");
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "price", "id");
            case "popular" -> Sort.by(Sort.Direction.DESC, "viewCount", "createdAt");
            default -> Sort.by(Sort.Direction.DESC, "createdAt", "id");
        };
    }

    private PageResponse<MarketplaceListingResponse> toPageResponse(Page<MarketplaceListing> result) {
        return PageResponse.<MarketplaceListingResponse>builder()
                .content(result.getContent().stream().map(this::toResponse).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .hasNext(result.hasNext())
                .hasPrevious(result.hasPrevious())
                .last(result.isLast())
                .build();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private MarketplaceListingResponse toResponse(MarketplaceListing listing) {
        User seller = listing.getSeller();
        AuthorResponse sellerResponse = new AuthorResponse(
                seller.getId(),
                seller.getFullName(),
                seller.getNickname(),
                seller.getProfile(),
                seller.isVerified()
        );

        return MarketplaceListingResponse.builder()
                .id(listing.getId())
                .title(listing.getTitle())
                .description(listing.getDescription())
                .price(listing.getPrice())
                .currency(listing.getCurrency())
                .category(listing.getCategory())
                .condition(listing.getCondition())
                .status(listing.getStatus())
                .location(listing.getLocation())
                .negotiable(listing.isNegotiable())
                .images(new ArrayList<>(listing.getImages()))
                .viewCount(listing.getViewCount())
                .seller(sellerResponse)
                .createdAt(listing.getCreatedAt())
                .updatedAt(listing.getUpdatedAt())
                .soldAt(listing.getSoldAt())
                .build();
    }
}
