package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.config.LiveKitProperties;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class LiveKitServiceTest {

    @Test
    void generateJoinToken_returnsJwtWithRoomGrantsAndNeverLeaksSecret() {
        LiveKitProperties properties = new LiveKitProperties();
        properties.setUrl("wss://example.livekit.cloud");
        properties.setApiKey("test-api-key");
        properties.setApiSecret("test-secret-that-must-not-leak");
        properties.setTokenTtlSeconds(600);

        LiveKitService service = new LiveKitService(properties);
        Instant before = Instant.now();
        LiveKitService.IssuedToken issued = service.generateJoinToken(
                "call_room_123",
                "user_7",
                "Alice",
                "{\"userId\":7}"
        );

        assertNotNull(issued.token());
        String[] parts = issued.token().split("\\.");
        assertEquals(3, parts.length);
        String payload = new String(
                Base64.getUrlDecoder().decode(parts[1]),
                StandardCharsets.UTF_8
        );
        assertTrue(payload.contains("call_room_123"));
        assertTrue(payload.contains("user_7"));
        assertTrue(payload.contains("Alice"));
        assertFalse(payload.contains("test-secret-that-must-not-leak"));
        assertFalse(issued.token().contains("test-secret-that-must-not-leak"));
        assertTrue(issued.expiresAt().isAfter(before.plusSeconds(590)));
        assertEquals("wss://example.livekit.cloud", service.getClientUrl());
    }

    @Test
    void requireConfigured_throwsServiceUnavailableWhenMissingCredentials() {
        LiveKitService service = new LiveKitService(new LiveKitProperties());

        CustomMessageException exception = assertThrows(
                CustomMessageException.class,
                service::requireConfigured
        );

        assertEquals(503, exception.getStatus());
    }

    @Test
    void clientUrlAndApiHostAreNormalizedFromHttpUrl() {
        LiveKitProperties properties = new LiveKitProperties();
        properties.setUrl("https://example.livekit.cloud");

        assertEquals("wss://example.livekit.cloud", properties.getClientUrl());
        assertEquals("https://example.livekit.cloud", properties.getApiHost());
        assertFalse(properties.isConfigured());
    }

    @Test
    void verifyWebhook_rejectsInvalidSignature() {
        LiveKitProperties properties = new LiveKitProperties();
        properties.setUrl("wss://example.livekit.cloud");
        properties.setApiKey("key");
        properties.setApiSecret("secret");
        LiveKitService service = new LiveKitService(properties);

        CustomMessageException exception = assertThrows(
                CustomMessageException.class,
                () -> service.verifyWebhook("{}", "invalid-signature")
        );

        assertEquals(401, exception.getStatus());
    }
}
