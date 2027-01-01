package com.kh.chamreunvira.springboot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.livekit")
public class LiveKitProperties {

    private String url = "";
    private String apiKey = "";
    private String apiSecret = "";
    private long tokenTtlSeconds = 3600;
    private long invitationTtlSeconds = 60;
    private int maxGroupParticipants = 20;

    public boolean isConfigured() {
        return hasText(url) && hasText(apiKey) && hasText(apiSecret);
    }

    /**
     * WebSocket URL returned to the browser for livekit-client.
     */
    public String getClientUrl() {
        String normalized = url == null ? "" : url.trim();
        if (normalized.startsWith("https://")) {
            return "wss://" + normalized.substring("https://".length());
        }
        if (normalized.startsWith("http://")) {
            return "ws://" + normalized.substring("http://".length());
        }
        return normalized;
    }

    /**
     * HTTP(S) base URL used by the LiveKit server SDK for REST/Twirp calls.
     */
    public String getApiHost() {
        String normalized = url == null ? "" : url.trim();
        if (normalized.startsWith("wss://")) {
            return "https://" + normalized.substring("wss://".length());
        }
        if (normalized.startsWith("ws://")) {
            return "http://" + normalized.substring("ws://".length());
        }
        return normalized;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
