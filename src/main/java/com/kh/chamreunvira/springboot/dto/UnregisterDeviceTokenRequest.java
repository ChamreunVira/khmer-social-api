package com.kh.chamreunvira.springboot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UnregisterDeviceTokenRequest {

    @NotBlank(message = "FCM device token is required")
    @Size(max = 512, message = "Device token is too long")
    private String token;
}
