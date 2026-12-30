package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class StoryRequest {

    private String type; // "image" or "text"
    private String caption;
    private String bgColor;
    private MultipartFile file;
    private MultipartFile audio;
}
