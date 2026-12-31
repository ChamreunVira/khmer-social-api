package com.kh.chamreunvira.springboot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UnsubscribePushRequest {

    @NotBlank(message = "Push endpoint is required")
    @Size(max = 1000, message = "Push endpoint is too long")
    private String endpoint;
}
