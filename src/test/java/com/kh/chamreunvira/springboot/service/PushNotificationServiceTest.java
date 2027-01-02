package com.kh.chamreunvira.springboot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kh.chamreunvira.springboot.config.PushProperties;
import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.model.DeviceToken;
import com.kh.chamreunvira.springboot.model.NotificationPreference;
import com.kh.chamreunvira.springboot.model.PushSubscription;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.NotificationPreferenceRepository;
import com.kh.chamreunvira.springboot.repository.PushSubscriptionRepository;
import com.kh.chamreunvira.springboot.service.impl.PushNotificationServiceImpl;
import com.kh.chamreunvira.springboot.service.push.PushMessage;
import com.kh.chamreunvira.springboot.service.push.WebPushClient;
import com.kh.chamreunvira.springboot.service.push.WebPushResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PushNotificationServiceTest {

    @Mock
    private PushSubscriptionRepository pushSubscriptionRepository;
    @Mock
    private NotificationPreferenceRepository notificationPreferenceRepository;
    @Mock
    private DeviceTokenService deviceTokenService;
    @Mock
    private FcmPushService fcmPushService;
    @Mock
    private WebPushClient webPushClient;
    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private PushNotificationServiceImpl pushService;

    private PushProperties pushProperties;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        pushProperties = new PushProperties();
        objectMapper = new ObjectMapper();
        lenient().doAnswer(invocation -> {
            Consumer<TransactionStatus> action = invocation.getArgument(0);
            action.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
        // Re-create with real collaborators so ObjectMapper/Properties are not mocks.
        pushService = new PushNotificationServiceImpl(
                pushSubscriptionRepository,
                notificationPreferenceRepository,
                deviceTokenService,
                fcmPushService,
                webPushClient,
                pushProperties,
                objectMapper,
                transactionTemplate
        );
    }

    @Test
    void send_deliversToAllDevicesAndCleansInvalidSubscription() {
        User user = user(1L);
        PushSubscription valid = subscription(1L, user, "https://push.example/valid");
        PushSubscription invalid = subscription(2L, user, "https://push.example/gone");
        when(notificationPreferenceRepository.findByUserIdAndNotificationType(1L, NotificationType.CHAT_MESSAGE))
                .thenReturn(Optional.empty());
        when(pushSubscriptionRepository.findByUserId(1L)).thenReturn(List.of(valid, invalid));
        when(webPushClient.isConfigured()).thenReturn(true);
        when(webPushClient.sendWithRetry(eq(valid), anyString())).thenReturn(WebPushResult.success(201));
        when(webPushClient.sendWithRetry(eq(invalid), anyString()))
                .thenReturn(WebPushResult.invalid(410, "gone"));

        pushService.send(1L, NotificationType.CHAT_MESSAGE, PushMessage.builder()
                .title("New message")
                .body("Bob sent you a message.")
                .url("/chats/10")
                .type(NotificationType.CHAT_MESSAGE)
                .notificationId(55L)
                .build());

        verify(webPushClient).sendWithRetry(eq(valid), contains("\"url\":\"/chats/10\""));
        verify(webPushClient).sendWithRetry(eq(invalid), anyString());
        verify(pushSubscriptionRepository).deleteByEndpointIn(List.of("https://push.example/gone"));
        verify(pushSubscriptionRepository).saveAll(List.of(valid));
    }

    @Test
    void send_chatMessageIncludesSenderIconTagAndTopLevelMetadata() {
        User user = user(1L);
        PushSubscription sub = subscription(1L, user, "https://push.example/chat");
        when(notificationPreferenceRepository.findByUserIdAndNotificationType(1L, NotificationType.CHAT_MESSAGE))
                .thenReturn(Optional.empty());
        when(pushSubscriptionRepository.findByUserId(1L)).thenReturn(List.of(sub));
        when(webPushClient.isConfigured()).thenReturn(true);
        when(webPushClient.sendWithRetry(eq(sub), anyString())).thenReturn(WebPushResult.success(201));

        pushService.send(1L, NotificationType.CHAT_MESSAGE, PushMessage.builder()
                .title("Alice")
                .body("Hello")
                .url("/messages/42")
                .icon("https://cdn/avatar.png")
                .tag("chat-42")
                .type(NotificationType.CHAT_MESSAGE)
                .notificationId(90L)
                .data(Map.of(
                        "conversationId", 42L,
                        "senderName", "Alice",
                        "senderAvatar", "https://cdn/avatar.png",
                        "preview", "Hello"
                ))
                .build());

        verify(webPushClient).sendWithRetry(eq(sub), contains("\"icon\":\"https://cdn/avatar.png\""));
        verify(webPushClient).sendWithRetry(eq(sub), contains("\"tag\":\"chat-42\""));
        verify(webPushClient).sendWithRetry(eq(sub), contains("\"conversationId\":42"));
        verify(webPushClient).sendWithRetry(eq(sub), contains("\"senderName\":\"Alice\""));
    }

    @Test
    void send_skipsWhenPushPreferenceDisabled() {
        NotificationPreference disabled = NotificationPreference.builder()
                .user(user(1L))
                .notificationType(NotificationType.FRIEND_POST)
                .pushEnabled(false)
                .build();
        when(notificationPreferenceRepository.findByUserIdAndNotificationType(1L, NotificationType.FRIEND_POST))
                .thenReturn(Optional.of(disabled));

        pushService.send(1L, NotificationType.FRIEND_POST, PushMessage.builder().title("New post").build());

        verifyNoInteractions(pushSubscriptionRepository);
        verifyNoInteractions(webPushClient);
    }

    @Test
    void send_transientFailureIsRetriedAndDoesNotDeleteSubscription() {
        User user = user(1L);
        PushSubscription sub = subscription(1L, user, "https://push.example/flaky");
        when(notificationPreferenceRepository.findByUserIdAndNotificationType(1L, NotificationType.POST_LIKE))
                .thenReturn(Optional.empty());
        when(pushSubscriptionRepository.findByUserId(1L)).thenReturn(List.of(sub));
        when(webPushClient.isConfigured()).thenReturn(true);
        when(webPushClient.sendWithRetry(eq(sub), anyString()))
                .thenReturn(WebPushResult.transientFailure(503, "busy"));

        pushService.send(1L, NotificationType.POST_LIKE, PushMessage.builder().title("New like").build());

        verify(pushSubscriptionRepository, never()).deleteByEndpointIn(anyCollection());
        verify(pushSubscriptionRepository, never()).saveAll(anyList());
    }

    @Test
    void sendBulk_filtersDisabledUsersAndSkipsUnconfiguredClient() {
        User enabled = user(1L);
        User disabled = user(2L);
        PushSubscription enabledSub = subscription(1L, enabled, "https://push.example/one");
        when(notificationPreferenceRepository.findByUserIdInAndNotificationType(anyCollection(), eq(NotificationType.FRIEND_POST)))
                .thenReturn(List.of(NotificationPreference.builder()
                        .user(disabled)
                        .notificationType(NotificationType.FRIEND_POST)
                        .pushEnabled(false)
                        .build()));
        when(pushSubscriptionRepository.findByUserIdIn(anyCollection())).thenReturn(List.of(enabledSub));
        when(webPushClient.isConfigured()).thenReturn(true);
        when(webPushClient.sendWithRetry(eq(enabledSub), anyString())).thenReturn(WebPushResult.success(201));

        pushService.sendBulk(Map.of(
                1L, PushMessage.builder().title("New post").notificationId(1L).build(),
                2L, PushMessage.builder().title("New post").notificationId(2L).build()
        ), NotificationType.FRIEND_POST);

        verify(webPushClient, times(1)).sendWithRetry(eq(enabledSub), anyString());
        verify(pushSubscriptionRepository).saveAll(List.of(enabledSub));
    }

    @Test
    void sendBulk_doesNothingWhenClientIsNotConfigured() {
        User user = user(1L);
        PushSubscription sub = subscription(1L, user, "https://push.example/one");
        when(notificationPreferenceRepository.findByUserIdInAndNotificationType(anyCollection(), eq(NotificationType.FRIEND_POST)))
                .thenReturn(List.of());
        when(pushSubscriptionRepository.findByUserIdIn(anyCollection())).thenReturn(List.of(sub));
        when(webPushClient.isConfigured()).thenReturn(false);

        pushService.sendBulk(Map.of(1L, PushMessage.builder().title("New post").build()), NotificationType.FRIEND_POST);

        verify(webPushClient, never()).sendWithRetry(any(), anyString());
    }

    @Test
    void send_usesFcmOnlyWhenFirebaseIsConfigured() {
        User user = user(1L);
        DeviceToken token = DeviceToken.builder()
                .id(1L)
                .user(user)
                .token("fcm-device-token")
                .active(true)
                .build();
        when(notificationPreferenceRepository.findByUserIdAndNotificationType(1L, NotificationType.FRIEND_REQUEST))
                .thenReturn(Optional.empty());
        when(fcmPushService.isConfigured()).thenReturn(true);
        when(deviceTokenService.getActiveTokensForUser(1L)).thenReturn(List.of(token));

        PushMessage message = PushMessage.builder()
                .title("New friend request")
                .body("Bob sent you a friend request.")
                .url("/bob")
                .type(NotificationType.FRIEND_REQUEST)
                .build();

        pushService.send(1L, NotificationType.FRIEND_REQUEST, message);

        verify(fcmPushService).sendToTokens(List.of("fcm-device-token"), message);
        verifyNoInteractions(webPushClient, pushSubscriptionRepository);
    }

    private User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setUsername("user" + id);
        user.setEmail("user" + id + "@example.com");
        return user;
    }

    private PushSubscription subscription(Long id, User user, String endpoint) {
        return PushSubscription.builder()
                .id(id)
                .user(user)
                .endpoint(endpoint)
                .p256dh("key")
                .auth("auth")
                .build();
    }
}
