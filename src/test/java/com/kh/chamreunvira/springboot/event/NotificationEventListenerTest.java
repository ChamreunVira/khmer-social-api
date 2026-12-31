package com.kh.chamreunvira.springboot.event;

import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private NotificationEventListener listener;

    @Test
    void onPostPublished_notifiesFriendsOfAuthor() {
        listener.onPostPublished(new PostPublishedEvent(100L, 1L));
        verify(notificationService).notifyFriendsOfNewPost(100L, 1L);
    }

    @Test
    void onFriendRequestSent_notifiesReceiver() {
        listener.onFriendRequestSent(new FriendRequestSentEvent(50L, 1L, 2L));
        verify(notificationService).createNotification(2L, 1L, NotificationType.FRIEND_REQUEST, 50L);
    }

    @Test
    void onFriendRequestAccepted_notifiesSenderWithAccepterAsActorAndReference() {
        listener.onFriendRequestAccepted(new FriendRequestAcceptedEvent(50L, 1L, 2L));
        verify(notificationService).createNotification(1L, 2L, NotificationType.FRIEND_ACCEPTED, 2L);
    }

    @Test
    void listenerSwallowsExceptionsSoMainActionNeverFails() {
        when(notificationService.notifyFriendsOfNewPost(100L, 1L))
                .thenThrow(new RuntimeException("DB hiccup"));

        assertDoesNotThrow(() -> listener.onPostPublished(new PostPublishedEvent(100L, 1L)));
    }
}
