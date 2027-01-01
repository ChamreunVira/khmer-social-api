package com.kh.chamreunvira.springboot.event;

import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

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
    void onPostLiked_notifiesAuthor() {
        listener.onPostLiked(new PostLikedEvent(100L, 2L, 1L));
        verify(notificationService).notifyPostLiked(100L, 2L, 1L);
    }

    @Test
    void onCommentCreated_notifiesCommentParticipants() {
        listener.onCommentCreated(new CommentCreatedEvent(5L, 100L, 2L, 1L, 4L, 3L, "hi @alice"));
        verify(notificationService).notifyCommentCreated(5L, 100L, 2L, 1L, 4L, 3L, "hi @alice");
    }

    @Test
    void onPostShared_notifiesAuthor() {
        listener.onPostShared(new PostSharedEvent(100L, 2L, 1L));
        verify(notificationService).notifyPostShared(100L, 2L, 1L);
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
    void onChatMessageSent_notifiesRecipient() {
        listener.onChatMessageSent(new ChatMessageSentEvent(30L, 300L, 1L, 2L));
        verify(notificationService).notifyChatMessage(30L, 300L, 1L, List.of(2L));
    }

    @Test
    void onGroupChatMessageSent_notifiesAllRecipients() {
        listener.onGroupChatMessageSent(new GroupChatMessageSentEvent(30L, 301L, 1L, List.of(2L, 3L)));
        verify(notificationService).notifyChatMessage(30L, 301L, 1L, List.of(2L, 3L));
    }

    @Test
    void listenerSwallowsExceptionsSoMainActionNeverFails() {
        when(notificationService.notifyFriendsOfNewPost(100L, 1L))
                .thenThrow(new RuntimeException("DB hiccup"));

        assertDoesNotThrow(() -> listener.onPostPublished(new PostPublishedEvent(100L, 1L)));
    }
}
