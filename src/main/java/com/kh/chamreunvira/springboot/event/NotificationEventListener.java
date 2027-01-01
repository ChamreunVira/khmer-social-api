package com.kh.chamreunvira.springboot.event;

import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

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
    public void onPostLiked(PostLikedEvent event) {
        try {
            notificationService.notifyPostLiked(event.postId(), event.actorId(), event.postAuthorId());
        } catch (Exception ex) {
            log.error("Failed to create POST_LIKE notification for postId={}", event.postId(), ex);
        }
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onCommentCreated(CommentCreatedEvent event) {
        try {
            notificationService.notifyCommentCreated(
                    event.commentId(),
                    event.postId(),
                    event.actorId(),
                    event.postAuthorId(),
                    event.parentCommentId(),
                    event.parentCommentAuthorId(),
                    event.content()
            );
        } catch (Exception ex) {
            log.error("Failed to create comment notifications for commentId={}", event.commentId(), ex);
        }
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPostShared(PostSharedEvent event) {
        try {
            notificationService.notifyPostShared(event.postId(), event.actorId(), event.postAuthorId());
        } catch (Exception ex) {
            log.error("Failed to create POST_SHARE notification for postId={}", event.postId(), ex);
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
            notificationService.notifyChatMessage(
                    event.conversationId(),
                    event.messageId(),
                    event.senderId(),
                    List.of(event.recipientId())
            );
        } catch (Exception ex) {
            log.error("Failed to create CHAT_MESSAGE notification for conversationId={}", event.conversationId(), ex);
        }
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onGroupChatMessageSent(GroupChatMessageSentEvent event) {
        try {
            notificationService.notifyChatMessage(
                    event.conversationId(),
                    event.messageId(),
                    event.senderId(),
                    event.recipientIds()
            );
        } catch (Exception ex) {
            log.error("Failed to create group CHAT_MESSAGE notifications for conversationId={}",
                    event.conversationId(), ex);
        }
    }
}
