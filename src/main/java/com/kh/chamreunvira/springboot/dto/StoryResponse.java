package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class StoryResponse {

    private Long id;
    private String type;
    private String mediaUrl;
    private String caption;
    private String bgColor;
    private String audioUrl;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private AuthorResponse author;
}
