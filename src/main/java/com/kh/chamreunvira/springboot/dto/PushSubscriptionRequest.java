package com.kh.chamreunvira.springboot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PushSubscriptionRequest {

    @NotBlank(message = "Push endpoint is required")
    @Size(max = 1000, message = "Push endpoint is too long")
    private String endpoint;

    @NotBlank(message = "p256dh key is required")
    @Size(max = 512, message = "p256dh key is too long")
    private String p256dh;

    @NotBlank(message = "auth key is required")
    @Size(max = 256, message = "auth key is too long")
    private String auth;

    @Size(max = 255, message = "Device name is too long")
    private String deviceName;

    public PushSubscriptionRequest(String endpoint, String p256dh, String auth) {
        this(endpoint, p256dh, auth, null);
    }
}
