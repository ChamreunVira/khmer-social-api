package com.kh.chamreunvira.springboot.service;

import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import com.kh.chamreunvira.springboot.config.PushProperties;
import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.service.impl.FcmPushServiceImpl;
import com.kh.chamreunvira.springboot.service.push.PushMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FcmPushServiceTest {

    @Mock
    private ObjectProvider<FirebaseMessaging> messagingProvider;
    @Mock
    private FirebaseMessaging firebaseMessaging;
    @Mock
    private DeviceTokenService deviceTokenService;

    @Test
    void isConfigured_returnsFalseWhenBeanMissing() {
        when(messagingProvider.getIfAvailable()).thenReturn(null);
        FcmPushServiceImpl service = new FcmPushServiceImpl(messagingProvider, deviceTokenService, new PushProperties());

        assertFalse(service.isConfigured());
        service.sendToTokens(List.of("token-1"), PushMessage.builder().title("Hi").build());
        verifyNoInteractions(deviceTokenService);
    }

    @Test
    void sendToTokens_deactivatesUnregisteredTokensAndTouchesSucceeded() throws Exception {
        when(messagingProvider.getIfAvailable()).thenReturn(firebaseMessaging);

        SendResponse okResponse = mock(SendResponse.class);
        when(okResponse.isSuccessful()).thenReturn(true);

        FirebaseMessagingException unregisteredEx = mock(FirebaseMessagingException.class);
        when(unregisteredEx.getMessagingErrorCode()).thenReturn(MessagingErrorCode.UNREGISTERED);

        SendResponse failedResponse = mock(SendResponse.class);
        when(failedResponse.isSuccessful()).thenReturn(false);
        when(failedResponse.getException()).thenReturn(unregisteredEx);

        BatchResponse batchResponse = mock(BatchResponse.class);
        when(batchResponse.getResponses()).thenReturn(List.of(okResponse, failedResponse));
        when(firebaseMessaging.sendEachForMulticast(any(MulticastMessage.class))).thenReturn(batchResponse);

        FcmPushServiceImpl service = new FcmPushServiceImpl(messagingProvider, deviceTokenService, new PushProperties());
        assertTrue(service.isConfigured());

        service.sendToTokens(
                List.of("good-token", "expired-token"),
                PushMessage.builder()
                        .title("Alice liked your post")
                        .body("See what happened on khsocial.")
                        .url("/posts/10")
                        .type(NotificationType.POST_LIKE)
                        .notificationId(99L)
                        .build()
        );

        verify(deviceTokenService).touchLastUsed(List.of("good-token"));
        verify(deviceTokenService).deactivateInvalidTokens(List.of("expired-token"));
    }
}
