package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.AuthorResponse;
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
import com.kh.chamreunvira.springboot.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final NotificationRealtimeService realtimeService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getMyNotifications(int page, int size) {
        User currentUser = authService.getCurrentUser();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));

        Page<Notification> result = notificationRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(
                currentUser.getId(),
                PageRequest.of(safePage, safeSize)
        );

        return PageResponse.<NotificationResponse>builder()
                .content(result.getContent().stream().map(this::toResponse).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .hasNext(result.hasNext())
                .hasPrevious(result.hasPrevious())
                .last(result.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public long getMyUnreadCount() {
        User currentUser = authService.getCurrentUser();
        return notificationRepository.countByRecipientIdAndIsReadFalse(currentUser.getId());
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(Long notificationId) {
        User currentUser = authService.getCurrentUser();
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new CustomMessageException("Notification not found.", HttpStatus.NOT_FOUND.value()));

        if (!notification.getRecipient().getId().equals(currentUser.getId())) {
            throw new CustomMessageException(
                    "You do not have permission to update this notification.",
                    HttpStatus.FORBIDDEN.value()
            );
        }

        if (!notification.isRead()) {
            notification.setRead(true);
            notificationRepository.save(notification);
        }

        return toResponse(notification);
    }

    @Override
    @Transactional
    public int markAllAsRead() {
        User currentUser = authService.getCurrentUser();
        return notificationRepository.markAllAsReadByRecipientId(currentUser.getId());
    }

    @Override
    @Transactional
    public void subscribePush(PushSubscriptionRequest request) {
        User currentUser = authService.getCurrentUser();
        String endpoint = request.getEndpoint().trim();

        PushSubscription subscription = pushSubscriptionRepository.findByEndpoint(endpoint)
                .orElseGet(PushSubscription::new);

        // Always bind the endpoint to the currently authenticated user so shared devices do not leak notifications.
        subscription.setUser(currentUser);
        subscription.setEndpoint(endpoint);
        subscription.setP256dh(request.getP256dh().trim());
        subscription.setAuth(request.getAuth().trim());

        pushSubscriptionRepository.save(subscription);
    }

    @Override
    @Transactional
    public void unsubscribePush(String endpoint) {
        User currentUser = authService.getCurrentUser();
        pushSubscriptionRepository.deleteByEndpointAndUserId(endpoint.trim(), currentUser.getId());
    }

    @Override
    @Transactional
    public NotificationResponse createNotification(Long recipientId, Long actorId, NotificationType type, Long referenceId) {
        if (recipientId == null || actorId == null || recipientId.equals(actorId)) {
            return null;
        }

        User recipient = userRepository.findById(recipientId).orElse(null);
        User actor = userRepository.findById(actorId).orElse(null);
        if (recipient == null || actor == null) {
            log.warn("Skipping notification creation: recipient={} or actor={} not found", recipientId, actorId);
            return null;
        }

        Notification saved = notificationRepository.save(Notification.builder()
                .recipient(recipient)
                .actor(actor)
                .type(type)
                .referenceId(referenceId)
                .isRead(false)
                .build());

        NotificationResponse response = toResponse(saved);
        realtimeService.sendToUser(recipient.getEmail(), response);
        return response;
    }

    @Override
    @Transactional
    public List<NotificationResponse> notifyFriendsOfNewPost(Long postId, Long authorId) {
        User author = userRepository.findById(authorId).orElse(null);
        if (author == null) {
            log.warn("Skipping post notifications: author={} not found", authorId);
            return List.of();
        }

        List<FriendRequest> acceptedRelations = friendRequestRepository.findBySenderAndStatusOrReceiverAndStatus(
                author,
                FriendRequestStatus.ACCEPTED,
                author,
                FriendRequestStatus.ACCEPTED
        );

        Set<Long> recipientIds = new LinkedHashSet<>();
        for (FriendRequest relation : acceptedRelations) {
            User friend = relation.getSender().getId().equals(authorId)
                    ? relation.getReceiver()
                    : relation.getSender();
            if (friend != null && !friend.getId().equals(authorId)) {
                recipientIds.add(friend.getId());
            }
        }

        if (recipientIds.isEmpty()) {
            return List.of();
        }

        List<Notification> toSave = new ArrayList<>(recipientIds.size());
        for (Long recipientId : recipientIds) {
            User recipientRef = userRepository.getReferenceById(recipientId);
            toSave.add(Notification.builder()
                    .recipient(recipientRef)
                    .actor(author)
                    .type(NotificationType.FRIEND_POST)
                    .referenceId(postId)
                    .isRead(false)
                    .build());
        }

        List<Notification> savedNotifications = notificationRepository.saveAll(toSave);
        List<NotificationResponse> responses = new ArrayList<>(savedNotifications.size());
        for (Notification saved : savedNotifications) {
            NotificationResponse response = toResponse(saved);
            responses.add(response);
            realtimeService.sendToUser(saved.getRecipient().getEmail(), response);
        }
        return responses;
    }

    private NotificationResponse toResponse(Notification notification) {
        User actor = notification.getActor();
        AuthorResponse actorResponse = new AuthorResponse(
                actor.getId(),
                actor.getFullName(),
                actor.getNickname(),
                actor.getProfile(),
                actor.isVerified()
        );

        return NotificationResponse.builder()
                .id(notification.getId())
                .actor(actorResponse)
                .type(notification.getType())
                .referenceId(notification.getReferenceId())
                .read(notification.isRead())
                .createdAt(notification.getCreatedAt())
                .build();
    }
}
