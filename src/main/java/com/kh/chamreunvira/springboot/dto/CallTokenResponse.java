package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Short description of the token response returned to the authenticated caller.
 * The LiveKit API secret never leaves the backend; only the signed JWT and
 * public WebSocket URL are returned.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallTokenResponse {

    private String token;
    private String url;
    private String roomName;
    private String identity;
    private String name;
    private Instant expiresAt;
    private CallResponse call;
}
