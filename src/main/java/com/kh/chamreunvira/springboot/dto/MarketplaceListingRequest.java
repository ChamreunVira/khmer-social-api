package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.ListingCondition;
import com.kh.chamreunvira.springboot.enumz.MarketplaceCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MarketplaceListingRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 150, message = "Title must be 150 characters or fewer")
    private String title;

    @NotBlank(message = "Description is required")
    @Size(max = 5000, message = "Description must be 5000 characters or fewer")
    private String description;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.0", message = "Price cannot be negative")
    @Digits(integer = 10, fraction = 2, message = "Price must have at most 10 whole digits and 2 decimals")
    private BigDecimal price;

    @Size(max = 10, message = "Currency must be 10 characters or fewer")
    private String currency;

    @NotNull(message = "Category is required")
    private MarketplaceCategory category;

    @NotNull(message = "Condition is required")
    private ListingCondition condition;

    @NotBlank(message = "Location is required")
    @Size(max = 150, message = "Location must be 150 characters or fewer")
    private String location;

    private Boolean negotiable;

    /** Existing image URLs to keep when updating a listing. */
    private List<String> keptImages;

    /** Newly uploaded images (up to 6 total per listing). */
    private List<MultipartFile> imageFiles;

    private Boolean removeImages;
}
