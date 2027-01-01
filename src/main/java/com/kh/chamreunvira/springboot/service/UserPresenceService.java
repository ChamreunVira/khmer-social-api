package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.ChatPresenceEvent;
import com.kh.chamreunvira.springboot.model.ChatConversation;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.ChatConversationRepository;
import com.kh.chamreunvira.springboot.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Tracks authenticated WebSocket sessions and broadcasts online/offline
 * presence changes to the user's conversation partners.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserPresenceService {

    private final UserRepository userRepository;
    private final ChatConversationRepository chatConversationRepository;
    private final ChatRealtimeService chatRealtimeService;

    private final ConcurrentMap<String, Long> sessionUsers = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Set<String>> userSessions = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Instant> lastSeenAt = new ConcurrentHashMap<>();

    public synchronized void userConnected(String sessionId, String email) {
        if (sessionId == null || sessionId.isBlank() || email == null || email.isBlank()) {
            return;
        }
        if (sessionUsers.containsKey(sessionId)) {
            return;
        }

        Long userId = userRepository.findByEmail(email)
                .map(User::getId)
                .orElse(null);
        if (userId == null) {
            return;
        }

        Set<String> sessions = userSessions.computeIfAbsent(userId, key -> ConcurrentHashMap.newKeySet());
        boolean wasOnline = !sessions.isEmpty();
        sessions.add(sessionId);
        sessionUsers.put(sessionId, userId);

        if (!wasOnline) {
            lastSeenAt.remove(userId);
            broadcastPresence(userId, true, null);
        }
    }

    public synchronized void userDisconnected(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        Long userId = sessionUsers.remove(sessionId);
        if (userId == null) {
            return;
        }

        Set<String> sessions = userSessions.get(userId);
        if (sessions == null) {
            return;
        }
        sessions.remove(sessionId);
        if (!sessions.isEmpty()) {
            return;
        }

        userSessions.remove(userId);
        Instant offlineAt = Instant.now();
        lastSeenAt.put(userId, offlineAt);
        broadcastPresence(userId, false, offlineAt);
    }

    public boolean isOnline(Long userId) {
        if (userId == null) {
            return false;
        }
        Set<String> sessions = userSessions.get(userId);
        return sessions != null && !sessions.isEmpty();
    }

    public Instant getLastSeenAt(Long userId) {
        return userId == null ? null : lastSeenAt.get(userId);
    }

    private void broadcastPresence(Long userId, boolean online, Instant lastSeen) {
        ChatPresenceEvent event = ChatPresenceEvent.builder()
                .eventType("PRESENCE")
                .userId(userId)
                .online(online)
                .lastSeenAt(lastSeen)
                .build();

        Set<String> recipientEmails = new LinkedHashSet<>();
        List<ChatConversation> conversations = chatConversationRepository.findAllByUserId(userId);
        for (ChatConversation conversation : conversations) {
            User other = conversation.getOtherParticipant(userId);
            if (other != null && other.getEmail() != null && !other.getEmail().isBlank()) {
                recipientEmails.add(other.getEmail());
            }
        }

        for (String recipientEmail : recipientEmails) {
            chatRealtimeService.sendPresence(recipientEmail, event);
        }
    }
}
