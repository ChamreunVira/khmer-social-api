package com.kh.chamreunvira.springboot.service;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Tracks which conversations a user currently has open and visible in the
 * browser. A user can have multiple devices viewing different conversations,
 * so each user maps conversation IDs to their last heartbeat. State is
 * intentionally in-memory and expires automatically so a dropped tab cannot
 * suppress alerts forever.
 */
@Service
public class ActiveConversationService {

    private static final Duration ACTIVE_TTL = Duration.ofMinutes(3);

    private final ConcurrentMap<Long, ConcurrentMap<Long, Instant>> activeByUser = new ConcurrentHashMap<>();

    public void setActiveConversation(Long userId, Long conversationId) {
        if (userId == null || conversationId == null) {
            return;
        }
        Instant now = Instant.now();
        ConcurrentMap<Long, Instant> active = activeByUser.computeIfAbsent(
                userId,
                key -> new ConcurrentHashMap<>()
        );
        pruneExpired(active, now);
        active.put(conversationId, now);
    }

    public void clearActiveConversation(Long userId, Long conversationId) {
        if (userId == null) {
            return;
        }
        ConcurrentMap<Long, Instant> active = activeByUser.get(userId);
        if (active == null) {
            return;
        }
        if (conversationId == null) {
            activeByUser.remove(userId, active);
            return;
        }
        active.remove(conversationId);
        if (active.isEmpty()) {
            activeByUser.remove(userId, active);
        }
    }

    public boolean isActivelyViewing(Long userId, Long conversationId) {
        if (userId == null || conversationId == null) {
            return false;
        }
        ConcurrentMap<Long, Instant> active = activeByUser.get(userId);
        if (active == null) {
            return false;
        }
        Instant updatedAt = active.get(conversationId);
        if (updatedAt == null) {
            return false;
        }
        if (Duration.between(updatedAt, Instant.now()).compareTo(ACTIVE_TTL) > 0) {
            active.remove(conversationId, updatedAt);
            if (active.isEmpty()) {
                activeByUser.remove(userId, active);
            }
            return false;
        }
        return true;
    }

    private void pruneExpired(ConcurrentMap<Long, Instant> active, Instant now) {
        active.entrySet().removeIf(entry ->
                Duration.between(entry.getValue(), now).compareTo(ACTIVE_TTL) > 0);
    }
}
