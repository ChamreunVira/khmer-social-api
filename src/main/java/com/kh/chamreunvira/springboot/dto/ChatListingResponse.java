package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.ListingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatListingResponse {

    private Long id;
    private String title;
    private BigDecimal price;
    private String currency;
    private ListingStatus status;
    private String image;
}
