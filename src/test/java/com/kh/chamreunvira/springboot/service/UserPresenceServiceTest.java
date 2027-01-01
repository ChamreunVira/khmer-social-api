package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.ChatPresenceEvent;
import com.kh.chamreunvira.springboot.model.ChatConversation;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.ChatConversationRepository;
import com.kh.chamreunvira.springboot.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserPresenceServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ChatConversationRepository chatConversationRepository;
    @Mock
    private ChatRealtimeService chatRealtimeService;

    private UserPresenceService presenceService;
    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        presenceService = new UserPresenceService(
                userRepository,
                chatConversationRepository,
                chatRealtimeService
        );
        alice = user(1L, "alice", "alice@example.com");
        bob = user(2L, "bob", "bob@example.com");
    }

    @Test
    void multiSessionUser_staysOnlineUntilLastSessionDisconnects() {
        ChatConversation conversation = ChatConversation.builder()
                .id(10L)
                .conversationKey("u1-2-direct")
                .participantOne(alice)
                .participantTwo(bob)
                .build();
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(chatConversationRepository.findAllByUserId(1L)).thenReturn(List.of(conversation));

        presenceService.userConnected("session-1", "alice@example.com");
        presenceService.userConnected("session-2", "alice@example.com");

        assertTrue(presenceService.isOnline(1L));
        verify(chatRealtimeService, times(1)).sendPresence(eq("bob@example.com"), any());

        presenceService.userDisconnected("session-1");
        assertTrue(presenceService.isOnline(1L));
        verify(chatRealtimeService, never()).sendPresence(eq("bob@example.com"), argThat(event -> !event.isOnline()));

        presenceService.userDisconnected("session-2");
        assertFalse(presenceService.isOnline(1L));
        assertNotNull(presenceService.getLastSeenAt(1L));

        ArgumentCaptor<ChatPresenceEvent> eventCaptor = ArgumentCaptor.forClass(ChatPresenceEvent.class);
        verify(chatRealtimeService, times(2)).sendPresence(eq("bob@example.com"), eventCaptor.capture());
        List<ChatPresenceEvent> events = eventCaptor.getAllValues();
        assertTrue(events.get(0).isOnline());
        assertFalse(events.get(1).isOnline());
        assertEquals(1L, events.get(1).getUserId());
        assertEquals("PRESENCE", events.get(1).getEventType());
        assertNotNull(events.get(1).getLastSeenAt());
    }

    @Test
    void unknownSessionDisconnect_isIgnored() {
        presenceService.userDisconnected("missing-session");

        verifyNoInteractions(chatRealtimeService);
    }

    private User user(Long id, String username, String email) {
        User user = User.builder()
                .username(username)
                .nickname(username)
                .email(email)
                .password("secret")
                .profile("https://cdn/avatar.png")
                .roles(List.of())
                .verified(true)
                .build();
        user.setId(id);
        return user;
    }
}
