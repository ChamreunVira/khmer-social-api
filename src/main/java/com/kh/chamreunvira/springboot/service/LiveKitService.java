package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.config.LiveKitProperties;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import io.livekit.server.AccessToken;
import io.livekit.server.CanPublish;
import io.livekit.server.CanPublishData;
import io.livekit.server.CanSubscribe;
import io.livekit.server.CanUpdateOwnMetadata;
import io.livekit.server.RoomJoin;
import io.livekit.server.RoomName;
import io.livekit.server.RoomServiceClient;
import io.livekit.server.WebhookReceiver;
import livekit.LivekitWebhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Date;

/**
 * Isolates every interaction with the LiveKit server SDK. The API key and
 * secret are only read on the backend and are never returned to clients.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LiveKitService {

    private final LiveKitProperties properties;

    private volatile RoomServiceClient roomServiceClient;
    private volatile WebhookReceiver webhookReceiver;

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    public String getClientUrl() {
        return properties.getClientUrl();
    }

    public void requireConfigured() {
        if (!isConfigured()) {
            throw new CustomMessageException(
                    "Calling is not configured on the server.",
                    HttpStatus.SERVICE_UNAVAILABLE.value()
            );
        }
    }

    public IssuedToken generateJoinToken(
            String roomName,
            String identity,
            String displayName,
            String metadata
    ) {
        requireConfigured();
        long ttlSeconds = Math.max(60, properties.getTokenTtlSeconds());
        Instant expiresAt = Instant.now().plusSeconds(ttlSeconds);

        AccessToken token = new AccessToken(properties.getApiKey(), properties.getApiSecret());
        token.setIdentity(identity);
        token.setName(displayName);
        token.setMetadata(metadata);
        token.setExpiration(Date.from(expiresAt));
        token.addGrants(
                new RoomJoin(true),
                new RoomName(roomName),
                new CanPublish(true),
                new CanSubscribe(true),
                new CanPublishData(true),
                new CanUpdateOwnMetadata(true)
        );

        return new IssuedToken(token.toJwt(), expiresAt);
    }

    public void removeParticipant(String roomName, String identity) {
        if (!isConfigured() || roomName == null || identity == null) {
            return;
        }
        try {
            var response = getRoomServiceClient().removeParticipant(roomName, identity).execute();
            if (!response.isSuccessful()) {
                log.debug("LiveKit removeParticipant returned HTTP {} for room={} identity={}",
                        response.code(), roomName, identity);
            }
        } catch (Exception ex) {
            log.warn("Failed to remove LiveKit participant room={} identity={}: {}",
                    roomName, identity, ex.getMessage());
        }
    }

    public void deleteRoom(String roomName) {
        if (!isConfigured() || roomName == null) {
            return;
        }
        try {
            var response = getRoomServiceClient().deleteRoom(roomName).execute();
            if (!response.isSuccessful()) {
                log.debug("LiveKit deleteRoom returned HTTP {} for room={}", response.code(), roomName);
            }
        } catch (Exception ex) {
            log.warn("Failed to delete LiveKit room={}: {}", roomName, ex.getMessage());
        }
    }

    public LivekitWebhook.WebhookEvent verifyWebhook(String body, String authHeader) {
        requireConfigured();
        try {
            return getWebhookReceiver().receive(body, authHeader);
        } catch (Exception ex) {
            log.warn("Rejected LiveKit webhook: {}", ex.getMessage());
            throw new CustomMessageException("Invalid LiveKit webhook.", HttpStatus.UNAUTHORIZED.value());
        }
    }

    private RoomServiceClient getRoomServiceClient() {
        RoomServiceClient client = roomServiceClient;
        if (client == null) {
            synchronized (this) {
                client = roomServiceClient;
                if (client == null) {
                    client = RoomServiceClient.createClient(
                            properties.getApiHost(),
                            properties.getApiKey(),
                            properties.getApiSecret()
                    );
                    roomServiceClient = client;
                }
            }
        }
        return client;
    }

    private WebhookReceiver getWebhookReceiver() {
        WebhookReceiver receiver = webhookReceiver;
        if (receiver == null) {
            synchronized (this) {
                receiver = webhookReceiver;
                if (receiver == null) {
                    receiver = new WebhookReceiver(
                            properties.getApiKey(),
                            properties.getApiSecret()
                    );
                    webhookReceiver = receiver;
                }
            }
        }
        return receiver;
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }
}
