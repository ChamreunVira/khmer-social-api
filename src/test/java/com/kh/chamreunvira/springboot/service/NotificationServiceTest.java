package com.kh.chamreunvira.springboot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kh.chamreunvira.springboot.dto.NotificationCommand;
import com.kh.chamreunvira.springboot.dto.NotificationResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.dto.PushPublicKeyResponse;
import com.kh.chamreunvira.springboot.dto.PushSubscriptionRequest;
import com.kh.chamreunvira.springboot.enumz.ChatMessageType;
import com.kh.chamreunvira.springboot.enumz.FriendRequestStatus;
import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.enumz.PostVisibility;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.ChatMessage;
import com.kh.chamreunvira.springboot.model.Notification;
import com.kh.chamreunvira.springboot.model.NotificationPreference;
import com.kh.chamreunvira.springboot.model.Post;
import com.kh.chamreunvira.springboot.model.PushSubscription;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.ChatConversationMuteRepository;
import com.kh.chamreunvira.springboot.repository.ChatMessageRepository;
import com.kh.chamreunvira.springboot.repository.FriendRequestRepository;
import com.kh.chamreunvira.springboot.repository.NotificationPreferenceRepository;
import com.kh.chamreunvira.springboot.repository.NotificationRepository;
import com.kh.chamreunvira.springboot.repository.PostRepository;
import com.kh.chamreunvira.springboot.repository.PushSubscriptionRepository;
import com.kh.chamreunvira.springboot.repository.UserRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.impl.NotificationServiceImpl;
import com.kh.chamreunvira.springboot.service.push.PushMessage;
import com.kh.chamreunvira.springboot.service.push.WebPushClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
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
    private NotificationPreferenceRepository notificationPreferenceRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PostRepository postRepository;
    @Mock
    private ChatMessageRepository chatMessageRepository;
    @Mock
    private ChatConversationMuteRepository chatConversationMuteRepository;
    @Mock
    private ActiveConversationService activeConversationService;
    @Mock
    private AuthService authService;
    @Mock
    private NotificationRealtimeService realtimeService;
    @Mock
    private PushNotificationService pushNotificationService;
    @Mock
    private WebPushClient webPushClient;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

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
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(postRepository.findById(55L)).thenReturn(Optional.empty());
        when(friendRequestRepository.findFriendIdsByStatus(1L, FriendRequestStatus.ACCEPTED))
                .thenReturn(List.of(2L, 3L, 1L));
        when(userRepository.getReferenceById(2L)).thenReturn(bob);
        when(userRepository.getReferenceById(3L)).thenReturn(carol);
        when(notificationRepository.findByDedupeKeyIn(anyCollection())).thenReturn(List.of());
        when(notificationPreferenceRepository.findByUserIdInAndNotificationType(anyCollection(), eq(NotificationType.FRIEND_POST)))
                .thenReturn(List.of());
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
        assertTrue(captor.getValue().stream().allMatch(n -> n.getTitle() != null && !n.getTitle().isBlank()));
        verify(realtimeService).sendToUser(eq("bob@example.com"), any(NotificationResponse.class));
        verify(realtimeService).sendToUser(eq("carol@example.com"), any(NotificationResponse.class));
        verify(realtimeService, never()).sendToUser(eq("alice@example.com"), any(NotificationResponse.class));
        verify(pushNotificationService).sendBulk(anyMap(), eq(NotificationType.FRIEND_POST));
    }

    @Test
    void notifyFriendsOfNewPost_skipsPrivatePost() {
        Post privatePost = Post.builder()
                .title("Secret")
                .content("private")
                .visibility(PostVisibility.PRIVATE)
                .user(alice)
                .build();
        privatePost.setId(56L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(postRepository.findById(56L)).thenReturn(Optional.of(privatePost));

        List<NotificationResponse> created = notificationService.notifyFriendsOfNewPost(56L, 1L);

        assertTrue(created.isEmpty());
        verify(notificationRepository, never()).saveAll(anyList());
        verifyNoInteractions(realtimeService);
    }

    @Test
    void createNotification_skipsSelfNotification() {
        NotificationResponse result = notificationService.createNotification(1L, 1L, NotificationType.FRIEND_REQUEST, 99L);

        assertNull(result);
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void createNotification_respectsDisabledPreference() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        NotificationPreference disabled = NotificationPreference.builder()
                .user(bob)
                .notificationType(NotificationType.POST_LIKE)
                .inAppEnabled(false)
                .pushEnabled(false)
                .build();
        when(notificationPreferenceRepository.findByUserIdAndNotificationType(2L, NotificationType.POST_LIKE))
                .thenReturn(Optional.of(disabled));

        NotificationResponse response = notificationService.notifyPostLiked(10L, 1L, 2L);

        assertNull(response);
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(realtimeService);
        verifyNoInteractions(pushNotificationService);
    }

    @Test
    void createNotification_isIdempotentWhenDedupeKeyExists() {
        Notification existing = Notification.builder()
                .id(70L)
                .recipient(bob)
                .actor(alice)
                .type(NotificationType.POST_LIKE)
                .referenceId(10L)
                .dedupeKey("POST_LIKE:10:1")
                .createdAt(Instant.now())
                .build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(notificationRepository.findByDedupeKey("POST_LIKE:10:1")).thenReturn(Optional.of(existing));

        NotificationResponse response = notificationService.notifyPostLiked(10L, 1L, 2L);

        assertNotNull(response);
        assertEquals(70L, response.getId());
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(realtimeService);
        verifyNoInteractions(pushNotificationService);
    }

    @Test
    void createNotification_savesSendsRealtimeAndPush() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(notificationRepository.findByDedupeKey(anyString())).thenReturn(Optional.empty());
        when(notificationPreferenceRepository.findByUserIdAndNotificationType(2L, NotificationType.POST_COMMENT))
                .thenReturn(Optional.empty());
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification notification = inv.getArgument(0);
            notification.setId(120L);
            notification.setCreatedAt(Instant.now());
            return notification;
        });

        NotificationResponse response = notificationService.createNotification(NotificationCommand.builder()
                .recipientId(2L)
                .actorId(1L)
                .type(NotificationType.POST_COMMENT)
                .referenceId(10L)
                .body("Alice commented: hello")
                .data(Map.of("postId", 10L, "commentId", 5L))
                .dedupeKey("POST_COMMENT:5:2")
                .build());

        assertNotNull(response);
        assertEquals(120L, response.getId());
        assertEquals("Alice commented: hello", response.getBody());
        assertEquals("New comment", response.getTitle());
        assertEquals(10L, ((Number) response.getData().get("postId")).longValue());

        verify(realtimeService).sendToUser(eq("bob@example.com"), any(NotificationResponse.class));
        verify(pushNotificationService).send(eq(2L), eq(NotificationType.POST_COMMENT), any());
    }

    @Test
    void notifyCommentCreated_notifiesPostAuthorParentAuthorAndMentionsWithoutDuplicates() {
        User dave = user(4L, "Dave", "dave", "dave@example.com");
        Post post = Post.builder().title("Hi").content("Body").user(alice).visibility(PostVisibility.PUBLIC).build();
        post.setId(10L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(userRepository.findByNormalizedNicknames(anyCollection())).thenReturn(List.of(dave));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(userRepository.findById(3L)).thenReturn(Optional.of(carol));
        when(userRepository.findById(4L)).thenReturn(Optional.of(dave));
        when(notificationRepository.findByDedupeKey(anyString())).thenReturn(Optional.empty());
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification notification = inv.getArgument(0);
            notification.setId(200L);
            notification.setCreatedAt(Instant.now());
            return notification;
        });

        notificationService.notifyCommentCreated(
                99L,
                10L,
                1L,
                2L,
                88L,
                3L,
                "Nice post @dave"
        );

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(3)).save(captor.capture());
        List<Notification> saved = captor.getAllValues();
        assertEquals(List.of(2L, 3L, 4L), saved.stream().map(n -> n.getRecipient().getId()).toList());
        assertEquals(List.of(NotificationType.POST_COMMENT, NotificationType.COMMENT_REPLY, NotificationType.MENTION),
                saved.stream().map(Notification::getType).toList());
        assertTrue(saved.stream().allMatch(n -> n.getReferenceId().equals(10L)));
        assertTrue(saved.stream().allMatch(n -> n.getBody().contains("Nice post @dave")));
    }

    @Test
    void notifyChatMessage_createsOneNotificationPerRecipientWithMessageDedupe() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(userRepository.findById(3L)).thenReturn(Optional.of(carol));
        when(notificationRepository.findByDedupeKey(anyString())).thenReturn(Optional.empty());
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification notification = inv.getArgument(0);
            notification.setId(300L);
            notification.setCreatedAt(Instant.now());
            return notification;
        });

        notificationService.notifyChatMessage(40L, 777L, 1L, List.of(2L, 3L, 1L));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(captor.capture());
        assertEquals(List.of("CHAT_MESSAGE:777:2", "CHAT_MESSAGE:777:3"),
                captor.getAllValues().stream().map(Notification::getDedupeKey).toList());
        assertTrue(captor.getAllValues().stream().allMatch(n -> n.getReferenceId().equals(40L)));
    }

    @Test
    void notifyChatMessage_includesSenderAvatarPreviewAndMessagesTarget() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(chatMessageRepository.findById(888L)).thenReturn(Optional.of(ChatMessage.builder()
                .id(888L)
                .sender(alice)
                .content("Hello Bob!")
                .type(ChatMessageType.TEXT)
                .build()));
        when(notificationRepository.findByDedupeKey(anyString())).thenReturn(Optional.empty());
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification notification = inv.getArgument(0);
            notification.setId(301L);
            notification.setCreatedAt(Instant.now());
            return notification;
        });

        List<NotificationResponse> created = notificationService.notifyChatMessage(
                40L, 888L, 1L, List.of(2L)
        );

        assertEquals(1, created.size());
        NotificationResponse response = created.getFirst();
        assertEquals("alice", response.getTitle());
        assertEquals("Hello Bob!", response.getBody());
        assertEquals("https://example.com/avatar.png", response.getActor().getProfile());
        assertEquals(40L, ((Number) response.getData().get("conversationId")).longValue());
        assertEquals("alice", response.getData().get("senderName"));

        ArgumentCaptor<PushMessage> pushCaptor = ArgumentCaptor.forClass(PushMessage.class);
        verify(pushNotificationService).send(eq(2L), eq(NotificationType.CHAT_MESSAGE), pushCaptor.capture());
        PushMessage push = pushCaptor.getValue();
        assertEquals("/messages/40", push.getUrl());
        assertEquals("https://example.com/avatar.png", push.getIcon());
        assertEquals("chat-40", push.getTag());
        assertEquals("Hello Bob!", push.getBody());
    }

    @Test
    void notifyChatMessage_usesImageAndFilePreviewTextForAttachments() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(chatMessageRepository.findById(889L)).thenReturn(Optional.of(ChatMessage.builder()
                .id(889L)
                .sender(alice)
                .type(ChatMessageType.IMAGE)
                .build()));
        when(notificationRepository.findByDedupeKey(anyString())).thenReturn(Optional.empty());
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification notification = inv.getArgument(0);
            notification.setId(302L);
            notification.setCreatedAt(Instant.now());
            return notification;
        });

        List<NotificationResponse> imageNotification = notificationService.notifyChatMessage(
                40L, 889L, 1L, List.of(2L)
        );
        assertEquals("sent an image", imageNotification.getFirst().getBody());

        when(chatMessageRepository.findById(890L)).thenReturn(Optional.of(ChatMessage.builder()
                .id(890L)
                .sender(alice)
                .type(ChatMessageType.FILE)
                .build()));
        when(notificationRepository.findByDedupeKey(anyString())).thenReturn(Optional.empty());

        List<NotificationResponse> fileNotification = notificationService.notifyChatMessage(
                40L, 890L, 1L, List.of(2L)
        );
        assertEquals("sent a file", fileNotification.getFirst().getBody());
    }

    @Test
    void notifyChatMessage_skipsMutedConversation() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(chatConversationMuteRepository.existsByConversationIdAndUserId(40L, 2L)).thenReturn(true);

        List<NotificationResponse> created = notificationService.notifyChatMessage(
                40L, 777L, 1L, List.of(2L)
        );

        assertTrue(created.isEmpty());
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(pushNotificationService);
    }

    @Test
    void notifyChatMessage_skipsRecipientActivelyViewingConversation() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(activeConversationService.isActivelyViewing(2L, 40L)).thenReturn(true);

        List<NotificationResponse> created = notificationService.notifyChatMessage(
                40L, 777L, 1L, List.of(2L)
        );

        assertTrue(created.isEmpty());
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(pushNotificationService);
    }

    @Test
    void notifyChatMessage_respectsDisabledPrivateMessagePreference() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(notificationRepository.findByDedupeKey(anyString())).thenReturn(Optional.empty());
        when(notificationPreferenceRepository.findByUserIdAndNotificationType(2L, NotificationType.CHAT_MESSAGE))
                .thenReturn(Optional.of(NotificationPreference.builder()
                        .user(bob)
                        .notificationType(NotificationType.CHAT_MESSAGE)
                        .inAppEnabled(false)
                        .pushEnabled(false)
                        .build()));

        List<NotificationResponse> created = notificationService.notifyChatMessage(
                40L, 777L, 1L, List.of(2L)
        );

        assertTrue(created.isEmpty());
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(realtimeService);
        verifyNoInteractions(pushNotificationService);
    }

    @Test
    void notifyChatMessage_withPushOnlyPreferenceStillSendsPushWithoutInAppNotification() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(notificationRepository.findByDedupeKey(anyString())).thenReturn(Optional.empty());
        when(notificationPreferenceRepository.findByUserIdAndNotificationType(2L, NotificationType.CHAT_MESSAGE))
                .thenReturn(Optional.of(NotificationPreference.builder()
                        .user(bob)
                        .notificationType(NotificationType.CHAT_MESSAGE)
                        .inAppEnabled(false)
                        .pushEnabled(true)
                        .build()));

        List<NotificationResponse> created = notificationService.notifyChatMessage(
                40L, 777L, 1L, List.of(2L)
        );

        assertTrue(created.isEmpty());
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(realtimeService);
        ArgumentCaptor<PushMessage> pushCaptor = ArgumentCaptor.forClass(PushMessage.class);
        verify(pushNotificationService).send(
                eq(2L),
                eq(NotificationType.CHAT_MESSAGE),
                pushCaptor.capture()
        );
        assertEquals("/messages/40", pushCaptor.getValue().getUrl());
    }

    @Test
    void notifyChatMessage_neverNotifiesSender() {
        List<NotificationResponse> created = notificationService.notifyChatMessage(
                40L, 777L, 1L, List.of(1L)
        );

        assertTrue(created.isEmpty());
        verifyNoInteractions(notificationRepository);
        verifyNoInteractions(pushNotificationService);
    }

    @Test
    void getPushPublicKey_reportsConfigurationWithoutPrivateKey() {
        when(webPushClient.isConfigured()).thenReturn(true);
        when(webPushClient.getPublicKey()).thenReturn("public-key");

        PushPublicKeyResponse response = notificationService.getPushPublicKey();

        assertTrue(response.isEnabled());
        assertEquals("public-key", response.getPublicKey());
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
        verify(realtimeService).sendEventToUser(eq("bob@example.com"), any());
    }

    @Test
    void markAllAsRead_broadcastsSyncEvent() {
        when(authService.getCurrentUser()).thenReturn(bob);
        when(notificationRepository.markAllAsReadByRecipientId(2L)).thenReturn(3);

        int result = notificationService.markAllAsRead();

        assertEquals(3, result);
        verify(realtimeService).sendEventToUser(eq("bob@example.com"), any());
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
    void subscribePush_rejectsInsecureEndpoint() {
        when(authService.getCurrentUser()).thenReturn(alice);

        CustomMessageException ex = assertThrows(CustomMessageException.class, () ->
                notificationService.subscribePush(new PushSubscriptionRequest(
                        "http://push.example/device-1", "key", "auth"
                ))
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), ex.getStatus());
        verify(pushSubscriptionRepository, never()).save(any());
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
