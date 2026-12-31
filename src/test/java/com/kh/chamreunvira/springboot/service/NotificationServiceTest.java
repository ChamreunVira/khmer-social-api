package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.NotificationResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.dto.PushSubscriptionRequest;
import com.kh.chamreunvira.springboot.enumz.FriendRequestStatus;
import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.FriendRequest;
import com.kh.chamreunvira.springboot.model.Notification;
import com.kh.chamreunvira.springboot.model.PushSubscription;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.FriendRequestRepository;
import com.kh.chamreunvira.springboot.repository.NotificationRepository;
import com.kh.chamreunvira.springboot.repository.PushSubscriptionRepository;
import com.kh.chamreunvira.springboot.repository.UserRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.NotificationRealtimeService;
import com.kh.chamreunvira.springboot.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private PushSubscriptionRepository pushSubscriptionRepository;
    @Mock
    private FriendRequestRepository friendRequestRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthService authService;
    @Mock
    private NotificationRealtimeService realtimeService;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    private User alice;
    private User bob;
    private User carol;

    @BeforeEach
    void setUp() {
        alice = user(1L, "Alice", "alice", "alice@example.com");
        bob = user(2L, "Bob", "bob", "bob@example.com");
        carol = user(3L, "Carol", "carol", "carol@example.com");
    }

    @Test
    void notifyFriendsOfNewPost_notifiesAllAcceptedFriendsAndNotAuthor() {
        FriendRequest fr1 = new FriendRequest(10L, alice, bob, FriendRequestStatus.ACCEPTED, null);
        FriendRequest fr2 = new FriendRequest(11L, carol, alice, FriendRequestStatus.ACCEPTED, null);

        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(friendRequestRepository.findBySenderAndStatusOrReceiverAndStatus(
                alice, FriendRequestStatus.ACCEPTED, alice, FriendRequestStatus.ACCEPTED
        )).thenReturn(List.of(fr1, fr2));
        when(userRepository.getReferenceById(2L)).thenReturn(bob);
        when(userRepository.getReferenceById(3L)).thenReturn(carol);
        when(notificationRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<Notification> list = inv.getArgument(0);
            long id = 100L;
            for (Notification n : list) {
                n.setId(id++);
                n.setCreatedAt(Instant.now());
            }
            return list;
        });

        List<NotificationResponse> created = notificationService.notifyFriendsOfNewPost(55L, 1L);

        assertEquals(2, created.size());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Notification>> captor = ArgumentCaptor.forClass(List.class);
        verify(notificationRepository).saveAll(captor.capture());

        List<Long> recipientIds = captor.getValue().stream()
                .map(n -> n.getRecipient().getId())
                .toList();
        assertEquals(List.of(2L, 3L), recipientIds);
        assertFalse(recipientIds.contains(1L));
        assertTrue(captor.getValue().stream().allMatch(n -> n.getType() == NotificationType.FRIEND_POST));
        assertTrue(captor.getValue().stream().allMatch(n -> Long.valueOf(55L).equals(n.getReferenceId())));
        assertTrue(captor.getValue().stream().allMatch(n -> Long.valueOf(1L).equals(n.getActor().getId())));
        verify(realtimeService).sendToUser(eq("bob@example.com"), any(NotificationResponse.class));
        verify(realtimeService).sendToUser(eq("carol@example.com"), any(NotificationResponse.class));
        verify(realtimeService, never()).sendToUser(eq("alice@example.com"), any(NotificationResponse.class));
    }

    @Test
    void createNotification_skipsSelfNotification() {
        NotificationResponse result = notificationService.createNotification(1L, 1L, NotificationType.FRIEND_REQUEST, 99L);

        assertNull(result);
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void markAsRead_forbiddenWhenNotificationBelongsToAnotherUser() {
        Notification bobsNotification = Notification.builder()
                .id(77L)
                .recipient(bob)
                .actor(alice)
                .type(NotificationType.FRIEND_REQUEST)
                .referenceId(5L)
                .isRead(false)
                .createdAt(Instant.now())
                .build();

        when(authService.getCurrentUser()).thenReturn(carol);
        when(notificationRepository.findById(77L)).thenReturn(Optional.of(bobsNotification));

        CustomMessageException ex = assertThrows(
                CustomMessageException.class,
                () -> notificationService.markAsRead(77L)
        );

        assertEquals(HttpStatus.FORBIDDEN.value(), ex.getStatus());
        assertFalse(bobsNotification.isRead());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void markAsRead_notFoundWhenMissing() {
        when(authService.getCurrentUser()).thenReturn(alice);
        when(notificationRepository.findById(404L)).thenReturn(Optional.empty());

        CustomMessageException ex = assertThrows(
                CustomMessageException.class,
                () -> notificationService.markAsRead(404L)
        );

        assertEquals(HttpStatus.NOT_FOUND.value(), ex.getStatus());
    }

    @Test
    void markAsRead_marksOwnNotificationRead() {
        Notification notification = Notification.builder()
                .id(88L)
                .recipient(bob)
                .actor(alice)
                .type(NotificationType.FRIEND_POST)
                .referenceId(12L)
                .isRead(false)
                .createdAt(Instant.now())
                .build();

        when(authService.getCurrentUser()).thenReturn(bob);
        when(notificationRepository.findById(88L)).thenReturn(Optional.of(notification));

        NotificationResponse response = notificationService.markAsRead(88L);

        assertTrue(response.isRead());
        assertTrue(notification.isRead());
        verify(notificationRepository).save(notification);
    }

    @Test
    void getMyNotifications_alwaysQueriesCurrentUser() {
        Notification notification = Notification.builder()
                .id(1L)
                .recipient(alice)
                .actor(bob)
                .type(NotificationType.FRIEND_ACCEPTED)
                .referenceId(2L)
                .isRead(false)
                .createdAt(Instant.now())
                .build();

        when(authService.getCurrentUser()).thenReturn(alice);
        when(notificationRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(eq(1L), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(notification), PageRequest.of(0, 20), 1));

        PageResponse<NotificationResponse> page = notificationService.getMyNotifications(0, 20);

        assertEquals(1, page.getContent().size());
        assertEquals(NotificationType.FRIEND_ACCEPTED, page.getContent().getFirst().getType());
        assertEquals(2L, page.getContent().getFirst().getActor().getUserId());
    }

    @Test
    void subscribePush_reassignsSharedEndpointToCurrentUser() {
        PushSubscription existing = PushSubscription.builder()
                .id(9L)
                .user(bob)
                .endpoint("https://push.example/device-1")
                .p256dh("old-key")
                .auth("old-auth")
                .build();

        when(authService.getCurrentUser()).thenReturn(alice);
        when(pushSubscriptionRepository.findByEndpoint("https://push.example/device-1"))
                .thenReturn(Optional.of(existing));

        notificationService.subscribePush(new PushSubscriptionRequest(
                "https://push.example/device-1", "new-key", "new-auth"
        ));

        assertEquals(1L, existing.getUser().getId());
        assertEquals("new-key", existing.getP256dh());
        assertEquals("new-auth", existing.getAuth());
        verify(pushSubscriptionRepository).save(existing);
    }

    @Test
    void unsubscribePush_deletesOnlyForCurrentUser() {
        when(authService.getCurrentUser()).thenReturn(alice);

        notificationService.unsubscribePush("https://push.example/device-1");

        verify(pushSubscriptionRepository).deleteByEndpointAndUserId("https://push.example/device-1", 1L);
    }

    private User user(Long id, String name, String nickname, String email) {
        User u = new User();
        u.setId(id);
        u.setUsername(name);
        u.setNickname(nickname);
        u.setEmail(email);
        u.setProfile("https://example.com/avatar.png");
        u.setPassword("secret");
        return u;
    }
}
