package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.NotificationCommand;
import com.kh.chamreunvira.springboot.dto.NotificationResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.dto.PushPublicKeyResponse;
import com.kh.chamreunvira.springboot.dto.PushSubscriptionRequest;
import com.kh.chamreunvira.springboot.enumz.NotificationType;

import java.util.List;

public interface NotificationService {

    PageResponse<NotificationResponse> getMyNotifications(int page, int size);

    long getMyUnreadCount();

    NotificationResponse markAsRead(Long notificationId);

    int markAllAsRead();

    void subscribePush(PushSubscriptionRequest request);

    void unsubscribePush(String endpoint);

    PushPublicKeyResponse getPushPublicKey();

    NotificationResponse createNotification(Long recipientId, Long actorId, NotificationType type, Long referenceId);

    NotificationResponse createNotification(NotificationCommand command);

    List<NotificationResponse> notifyFriendsOfNewPost(Long postId, Long authorId);

    NotificationResponse notifyPostLiked(Long postId, Long actorId, Long postAuthorId);

    List<NotificationResponse> notifyCommentCreated(
            Long commentId,
            Long postId,
            Long actorId,
            Long postAuthorId,
            Long parentCommentId,
            Long parentCommentAuthorId,
            String content
    );

    List<NotificationResponse> notifyPostShared(Long postId, Long actorId, Long postAuthorId);

    List<NotificationResponse> notifyChatMessage(
            Long conversationId,
            Long messageId,
            Long senderId,
            List<Long> recipientIds
    );
}
