package com.kh.chamreunvira.springboot.event;

import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPostPublished(PostPublishedEvent event) {
        try {
            notificationService.notifyFriendsOfNewPost(event.postId(), event.authorId());
        } catch (Exception ex) {
            log.error("Failed to create FRIEND_POST notifications for postId={}", event.postId(), ex);
        }
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onFriendRequestSent(FriendRequestSentEvent event) {
        try {
            notificationService.createNotification(
                    event.receiverId(),
                    event.senderId(),
                    NotificationType.FRIEND_REQUEST,
                    event.requestId()
            );
        } catch (Exception ex) {
            log.error("Failed to create FRIEND_REQUEST notification for requestId={}", event.requestId(), ex);
        }
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onFriendRequestAccepted(FriendRequestAcceptedEvent event) {
        try {
            notificationService.createNotification(
                    event.senderId(),
                    event.accepterId(),
                    NotificationType.FRIEND_ACCEPTED,
                    event.accepterId()
            );
        } catch (Exception ex) {
            log.error("Failed to create FRIEND_ACCEPTED notification for requestId={}", event.requestId(), ex);
        }
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onChatMessageSent(ChatMessageSentEvent event) {
        try {
            notificationService.createNotification(
                    event.recipientId(),
                    event.senderId(),
                    NotificationType.CHAT_MESSAGE,
                    event.conversationId()
            );
        } catch (Exception ex) {
            log.error("Failed to create CHAT_MESSAGE notification for conversationId={}", event.conversationId(), ex);
        }
    }
}
