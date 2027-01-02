package com.kh.chamreunvira.springboot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeviceTokenRequest {

    @NotBlank(message = "FCM device token is required")
    @Size(max = 512, message = "Device token is too long")
    private String token;

    @Size(max = 255, message = "Device name is too long")
    private String deviceName;

    @Size(max = 100, message = "Browser name is too long")
    private String browser;
}
