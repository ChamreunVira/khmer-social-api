package com.kh.chamreunvira.springboot.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kh.chamreunvira.springboot.dto.AuthorResponse;
import com.kh.chamreunvira.springboot.dto.NotificationCommand;
import com.kh.chamreunvira.springboot.dto.NotificationResponse;
import com.kh.chamreunvira.springboot.dto.NotificationSyncEvent;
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
import com.kh.chamreunvira.springboot.service.ActiveConversationService;
import com.kh.chamreunvira.springboot.service.NotificationRealtimeService;
import com.kh.chamreunvira.springboot.service.NotificationService;
import com.kh.chamreunvira.springboot.service.PushNotificationService;
import com.kh.chamreunvira.springboot.service.push.PushMessage;
import com.kh.chamreunvira.springboot.service.push.WebPushClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final Pattern MENTION_PATTERN = Pattern.compile("(?<![\\w@])@([A-Za-z0-9_.]{2,30})");
    private static final int MAX_MENTIONS_PER_COMMENT = 5;
    private static final int BODY_SNIPPET_LENGTH = 160;

    private final NotificationRepository notificationRepository;
    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatConversationMuteRepository chatConversationMuteRepository;
    private final ActiveConversationService activeConversationService;
    private final AuthService authService;
    private final NotificationRealtimeService realtimeService;
    private final PushNotificationService pushNotificationService;
    private final WebPushClient webPushClient;
    private final ObjectMapper objectMapper;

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
            realtimeService.sendEventToUser(
                    currentUser.getEmail(),
                    new NotificationSyncEvent("READ", notification.getId())
            );
        }

        return toResponse(notification);
    }

    @Override
    @Transactional
    public int markAllAsRead() {
        User currentUser = authService.getCurrentUser();
        int updated = notificationRepository.markAllAsReadByRecipientId(currentUser.getId());
        if (updated > 0) {
            realtimeService.sendEventToUser(
                    currentUser.getEmail(),
                    new NotificationSyncEvent("READ_ALL", null)
            );
        }
        return updated;
    }

    @Override
    @Transactional
    public void subscribePush(PushSubscriptionRequest request) {
        User currentUser = authService.getCurrentUser();
        String endpoint = request.getEndpoint() == null ? "" : request.getEndpoint().trim();
        validatePushEndpoint(endpoint);
        String p256dh = request.getP256dh() == null ? "" : request.getP256dh().trim();
        String auth = request.getAuth() == null ? "" : request.getAuth().trim();
        if (p256dh.isEmpty() || auth.isEmpty()) {
            throw new CustomMessageException("Push subscription keys are required.", HttpStatus.BAD_REQUEST.value());
        }

        PushSubscription subscription = pushSubscriptionRepository.findByEndpoint(endpoint)
                .orElseGet(PushSubscription::new);

        // Always bind the endpoint to the currently authenticated user so shared devices do not leak notifications.
        subscription.setUser(currentUser);
        subscription.setEndpoint(endpoint);
        subscription.setP256dh(p256dh);
        subscription.setAuth(auth);
        String deviceName = request.getDeviceName();
        if (deviceName != null && !deviceName.trim().isEmpty()) {
            subscription.setDeviceName(truncate(deviceName.trim(), 255));
        }
        subscription.setUpdatedAt(Instant.now());

        pushSubscriptionRepository.save(subscription);
    }

    @Override
    @Transactional
    public void unsubscribePush(String endpoint) {
        User currentUser = authService.getCurrentUser();
        if (endpoint == null || endpoint.trim().isEmpty()) {
            return;
        }
        pushSubscriptionRepository.deleteByEndpointAndUserId(endpoint.trim(), currentUser.getId());
    }

    @Override
    public PushPublicKeyResponse getPushPublicKey() {
        boolean configured = webPushClient.isConfigured();
        return PushPublicKeyResponse.builder()
                .enabled(configured)
                .publicKey(configured ? webPushClient.getPublicKey() : null)
                .build();
    }

    @Override
    @Transactional
    public NotificationResponse createNotification(Long recipientId, Long actorId, NotificationType type, Long referenceId) {
        if (recipientId == null || actorId == null || recipientId.equals(actorId)) {
            return null;
        }
        String dedupeKey = type == null
                ? null
                : type.name() + ":" + (referenceId == null ? "none" : referenceId) + ":" + recipientId + ":" + actorId;
        return createNotification(NotificationCommand.builder()
                .recipientId(recipientId)
                .actorId(actorId)
                .type(type)
                .referenceId(referenceId)
                .dedupeKey(dedupeKey)
                .build());
    }

    @Override
    @Transactional
    public NotificationResponse createNotification(NotificationCommand command) {
        if (command == null || command.getRecipientId() == null || command.getActorId() == null) {
            return null;
        }
        Long recipientId = command.getRecipientId();
        Long actorId = command.getActorId();
        NotificationType type = command.getType();
        if (type == null || recipientId.equals(actorId)) {
            return null;
        }

        User recipient = userRepository.findById(recipientId).orElse(null);
        User actor = userRepository.findById(actorId).orElse(null);
        if (recipient == null || actor == null) {
            log.warn("Skipping notification creation: recipient={} or actor={} not found", recipientId, actorId);
            return null;
        }

        String dedupeKey = normalizeDedupeKey(command.getDedupeKey());
        if (dedupeKey != null) {
            Optional<Notification> existing = notificationRepository.findByDedupeKey(dedupeKey);
            if (existing.isPresent()) {
                return toResponse(existing.get());
            }
        }

        boolean inAppEnabled = true;
        boolean pushEnabled = true;
        Optional<NotificationPreference> preference =
                notificationPreferenceRepository.findByUserIdAndNotificationType(recipientId, type);
        if (preference != null && preference.isPresent()) {
            inAppEnabled = preference.get().isInAppEnabled();
            pushEnabled = preference.get().isPushEnabled();
        }
        if (!inAppEnabled && !pushEnabled) {
            return null;
        }

        String title = sanitizeText(
                command.getTitle() != null ? command.getTitle() : defaultTitle(type, actor),
                255
        );
        String body = sanitizeText(
                command.getBody() != null ? command.getBody() : defaultBody(type, actor),
                1000
        );
        Map<String, Object> data = command.getData() != null ? command.getData() : Map.of();

        Notification saved = null;
        NotificationResponse response = null;
        if (inAppEnabled) {
            saved = notificationRepository.save(Notification.builder()
                    .recipient(recipient)
                    .actor(actor)
                    .type(type)
                    .referenceId(command.getReferenceId())
                    .title(title)
                    .body(body)
                    .data(serializeData(data))
                    .dedupeKey(dedupeKey)
                    .isRead(false)
                    .build());
            response = toResponse(saved);
            realtimeService.sendToUser(recipient.getEmail(), response);
        }

        if (pushEnabled) {
            pushNotificationService.send(
                    recipientId,
                    type,
                    buildPushMessage(type, title, body, command.getReferenceId(), data, saved)
            );
        }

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

        Post post = postRepository.findById(postId).orElse(null);
        if (post != null && post.getVisibility() == PostVisibility.PRIVATE) {
            return List.of();
        }

        List<Long> friendIds = friendRequestRepository.findFriendIdsByStatus(
                authorId,
                FriendRequestStatus.ACCEPTED
        );

        Set<Long> recipientIds = new LinkedHashSet<>();
        if (friendIds != null) {
            for (Long friendId : friendIds) {
                if (friendId != null && !friendId.equals(authorId)) {
                    recipientIds.add(friendId);
                }
            }
        }

        if (recipientIds.isEmpty()) {
            return List.of();
        }

        String title = sanitizeText("New post from " + displayName(author), 255);
        String body = sanitizeText(postSnippet(post, author), 1000);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("postId", postId);
        data.put("authorId", authorId);

        Map<Long, NotificationPreference> preferences = loadPreferences(recipientIds, NotificationType.FRIEND_POST);
        Set<Long> inAppDisabled = new LinkedHashSet<>();
        Set<Long> pushDisabled = new LinkedHashSet<>();
        for (Long recipientId : recipientIds) {
            NotificationPreference preference = preferences.get(recipientId);
            if (preference != null && !preference.isInAppEnabled()) {
                inAppDisabled.add(recipientId);
            }
            if (preference != null && !preference.isPushEnabled()) {
                pushDisabled.add(recipientId);
            }
        }

        Map<Long, String> dedupeKeys = new LinkedHashMap<>();
        for (Long recipientId : recipientIds) {
            dedupeKeys.put(recipientId, "FRIEND_POST:" + postId + ":" + recipientId);
        }
        Set<String> existingKeys = new LinkedHashSet<>();
        try {
            List<Notification> existing = notificationRepository.findByDedupeKeyIn(dedupeKeys.values());
            if (existing != null) {
                for (Notification notification : existing) {
                    if (notification.getDedupeKey() != null) {
                        existingKeys.add(notification.getDedupeKey());
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Could not check existing post notifications: {}", ex.getMessage());
        }

        String dataJson = serializeData(data);
        List<Notification> toSave = new ArrayList<>(recipientIds.size());
        for (Long recipientId : recipientIds) {
            if (inAppDisabled.contains(recipientId) || existingKeys.contains(dedupeKeys.get(recipientId))) {
                continue;
            }
            User recipientRef = userRepository.getReferenceById(recipientId);
            toSave.add(Notification.builder()
                    .recipient(recipientRef)
                    .actor(author)
                    .type(NotificationType.FRIEND_POST)
                    .referenceId(postId)
                    .title(title)
                    .body(body)
                    .data(dataJson)
                    .dedupeKey(dedupeKeys.get(recipientId))
                    .isRead(false)
                    .build());
        }

        List<Notification> savedNotifications = toSave.isEmpty()
                ? List.of()
                : notificationRepository.saveAll(toSave);
        List<NotificationResponse> responses = new ArrayList<>(savedNotifications.size());
        Map<Long, Long> savedIdsByRecipient = new LinkedHashMap<>();
        for (Notification saved : savedNotifications) {
            Long recipientId = saved.getRecipient().getId();
            savedIdsByRecipient.put(recipientId, saved.getId());
            NotificationResponse response = toResponse(saved);
            responses.add(response);
            realtimeService.sendToUser(saved.getRecipient().getEmail(), response);
        }

        Map<Long, PushMessage> pushMessages = new LinkedHashMap<>();
        for (Long recipientId : recipientIds) {
            if (pushDisabled.contains(recipientId) || existingKeys.contains(dedupeKeys.get(recipientId))) {
                continue;
            }
            Notification saved = null;
            if (savedIdsByRecipient.containsKey(recipientId)) {
                saved = savedNotifications.stream()
                        .filter(item -> item.getRecipient().getId().equals(recipientId))
                        .findFirst()
                        .orElse(null);
            }
            pushMessages.put(
                    recipientId,
                    buildPushMessage(NotificationType.FRIEND_POST, title, body, postId, data, saved)
            );
        }
        if (!pushMessages.isEmpty()) {
            pushNotificationService.sendBulk(pushMessages, NotificationType.FRIEND_POST);
        }
        return responses;
    }

    @Override
    @Transactional
    public NotificationResponse notifyPostLiked(Long postId, Long actorId, Long postAuthorId) {
        if (postId == null || actorId == null || postAuthorId == null || actorId.equals(postAuthorId)) {
            return null;
        }
        return createNotification(NotificationCommand.builder()
                .recipientId(postAuthorId)
                .actorId(actorId)
                .type(NotificationType.POST_LIKE)
                .referenceId(postId)
                .dedupeKey("POST_LIKE:" + postId + ":" + actorId)
                .data(Map.of("postId", postId))
                .build());
    }

    @Override
    @Transactional
    public List<NotificationResponse> notifyCommentCreated(
            Long commentId,
            Long postId,
            Long actorId,
            Long postAuthorId,
            Long parentCommentId,
            Long parentCommentAuthorId,
            String content
    ) {
        if (commentId == null || actorId == null) {
            return List.of();
        }
        Map<Long, NotificationType> recipients = new LinkedHashMap<>();
        if (postAuthorId != null && !postAuthorId.equals(actorId)) {
            recipients.put(postAuthorId, NotificationType.POST_COMMENT);
        }
        if (parentCommentId != null
                && parentCommentAuthorId != null
                && !parentCommentAuthorId.equals(actorId)
                && canUserViewPost(postId, parentCommentAuthorId, postAuthorId)) {
            recipients.put(parentCommentAuthorId, NotificationType.COMMENT_REPLY);
        }

        for (User mentioned : resolveMentions(content)) {
            Long mentionedId = mentioned.getId();
            if (mentionedId == null || mentionedId.equals(actorId) || recipients.containsKey(mentionedId)) {
                continue;
            }
            if (!canUserViewPost(postId, mentionedId, postAuthorId)) {
                continue;
            }
            recipients.put(mentionedId, NotificationType.MENTION);
        }

        if (recipients.isEmpty()) {
            return List.of();
        }

        User actor = userRepository.findById(actorId).orElse(null);
        String actorName = actor != null ? displayName(actor) : "Someone";
        String snippet = snippet(content, 100);
        List<NotificationResponse> created = new ArrayList<>();
        for (Map.Entry<Long, NotificationType> entry : recipients.entrySet()) {
            NotificationType type = entry.getValue();
            String body = switch (type) {
                case COMMENT_REPLY -> snippet.isEmpty()
                        ? actorName + " replied to your comment."
                        : actorName + " replied to your comment: \"" + snippet + "\"";
                case MENTION -> snippet.isEmpty()
                        ? actorName + " mentioned you in a comment."
                        : actorName + " mentioned you in a comment: \"" + snippet + "\"";
                default -> snippet.isEmpty()
                        ? actorName + " commented on your post."
                        : actorName + " commented on your post: \"" + snippet + "\"";
            };
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("postId", postId);
            data.put("commentId", commentId);
            if (parentCommentId != null) {
                data.put("parentCommentId", parentCommentId);
            }
            NotificationResponse response = createNotification(NotificationCommand.builder()
                    .recipientId(entry.getKey())
                    .actorId(actorId)
                    .type(type)
                    .referenceId(postId)
                    .body(body)
                    .dedupeKey(type.name() + ":" + commentId + ":" + entry.getKey())
                    .data(data)
                    .build());
            if (response != null) {
                created.add(response);
            }
        }
        return created;
    }

    @Override
    @Transactional
    public List<NotificationResponse> notifyPostShared(Long postId, Long actorId, Long postAuthorId) {
        if (postId == null || actorId == null || postAuthorId == null || actorId.equals(postAuthorId)) {
            return List.of();
        }
        NotificationResponse response = createNotification(NotificationCommand.builder()
                .recipientId(postAuthorId)
                .actorId(actorId)
                .type(NotificationType.POST_SHARE)
                .referenceId(postId)
                .dedupeKey("POST_SHARE:" + postId + ":" + actorId)
                .data(Map.of("postId", postId))
                .build());
        return response == null ? List.of() : List.of(response);
    }

    @Override
    @Transactional
    public List<NotificationResponse> notifyChatMessage(
            Long conversationId,
            Long messageId,
            Long senderId,
            List<Long> recipientIds
    ) {
        if (conversationId == null || senderId == null || recipientIds == null || recipientIds.isEmpty()) {
            return List.of();
        }
        Set<Long> uniqueRecipients = new LinkedHashSet<>(recipientIds);
        uniqueRecipients.remove(senderId);
        if (uniqueRecipients.isEmpty()) {
            return List.of();
        }

        User sender = safeFindUser(senderId);
        ChatMessage message = safeFindChatMessage(messageId);
        String senderName = sanitizeText(displayName(sender), 120);
        String preview = chatPreview(message);
        String messageType = message != null && message.getType() != null
                ? message.getType().name()
                : ChatMessageType.TEXT.name();
        String senderAvatar = sender != null ? sender.getProfile() : null;
        String title = senderName == null || senderName.isBlank() ? "New message" : senderName;
        String body = preview;

        List<NotificationResponse> created = new ArrayList<>();
        for (Long recipientId : uniqueRecipients) {
            if (recipientId == null) {
                continue;
            }
            if (isConversationMuted(conversationId, recipientId)) {
                continue;
            }
            // If the recipient is actively viewing this conversation, the message
            // already appears in the open thread and is marked read there. Skip
            // the redundant notification/push alert entirely.
            if (isActivelyViewingConversation(recipientId, conversationId)) {
                continue;
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("conversationId", conversationId);
            if (messageId != null) {
                data.put("messageId", messageId);
            }
            data.put("senderId", senderId);
            data.put("senderName", senderName);
            if (senderAvatar != null && !senderAvatar.isBlank()) {
                data.put("senderAvatar", senderAvatar);
            }
            data.put("messageType", messageType);
            data.put("preview", preview);
            data.put("groupKey", "chat-" + conversationId);
            NotificationResponse response = createNotification(NotificationCommand.builder()
                    .recipientId(recipientId)
                    .actorId(senderId)
                    .type(NotificationType.CHAT_MESSAGE)
                    .referenceId(conversationId)
                    .title(title)
                    .body(body)
                    .dedupeKey("CHAT_MESSAGE:" + (messageId == null ? conversationId : messageId) + ":" + recipientId)
                    .data(data)
                    .build());
            if (response != null) {
                created.add(response);
            }
        }
        return created;
    }

    private User safeFindUser(Long userId) {
        if (userId == null || userRepository == null) {
            return null;
        }
        try {
            Optional<User> found = userRepository.findById(userId);
            return found != null ? found.orElse(null) : null;
        } catch (Exception ex) {
            log.debug("Could not load notification actor {}: {}", userId, ex.getMessage());
            return null;
        }
    }

    private ChatMessage safeFindChatMessage(Long messageId) {
        if (messageId == null || chatMessageRepository == null) {
            return null;
        }
        try {
            Optional<ChatMessage> found = chatMessageRepository.findById(messageId);
            return found != null ? found.orElse(null) : null;
        } catch (Exception ex) {
            log.debug("Could not load chat message {} for notification: {}", messageId, ex.getMessage());
            return null;
        }
    }

    private boolean isConversationMuted(Long conversationId, Long recipientId) {
        if (conversationId == null || recipientId == null || chatConversationMuteRepository == null) {
            return false;
        }
        try {
            return chatConversationMuteRepository.existsByConversationIdAndUserId(conversationId, recipientId);
        } catch (Exception ex) {
            log.debug("Could not check conversation mute state: {}", ex.getMessage());
            return false;
        }
    }

    private boolean isActivelyViewingConversation(Long recipientId, Long conversationId) {
        if (recipientId == null || conversationId == null || activeConversationService == null) {
            return false;
        }
        try {
            return activeConversationService.isActivelyViewing(recipientId, conversationId);
        } catch (Exception ex) {
            log.debug("Could not check active conversation state: {}", ex.getMessage());
            return false;
        }
    }

    private String chatPreview(ChatMessage message) {
        if (message == null) {
            return "sent you a message";
        }
        String content = message.getContent();
        if (content != null && !content.isBlank()) {
            String preview = sanitizeText(content, BODY_SNIPPET_LENGTH);
            if (preview != null && !preview.isBlank()) {
                return preview;
            }
        }
        ChatMessageType type = message.getType() == null ? ChatMessageType.TEXT : message.getType();
        return switch (type) {
            case IMAGE -> "sent an image";
            case AUDIO -> "sent an audio message";
            case VIDEO -> "sent a video";
            case FILE -> "sent a file";
            case TEXT -> "sent you a message";
        };
    }

    private List<User> resolveMentions(String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }
        Matcher matcher = MENTION_PATTERN.matcher(content);
        Set<String> names = new LinkedHashSet<>();
        while (matcher.find() && names.size() < MAX_MENTIONS_PER_COMMENT) {
            names.add(matcher.group(1).toLowerCase());
        }
        if (names.isEmpty()) {
            return List.of();
        }
        try {
            List<User> users = userRepository.findByNormalizedNicknames(names);
            return users == null ? List.of() : users;
        } catch (Exception ex) {
            log.debug("Could not resolve mentioned users: {}", ex.getMessage());
            return List.of();
        }
    }

    private boolean canUserViewPost(Long postId, Long userId, Long postAuthorId) {
        if (postId == null || userId == null) {
            return false;
        }
        if (postAuthorId != null && postAuthorId.equals(userId)) {
            return true;
        }
        try {
            Post post = postRepository.findById(postId).orElse(null);
            if (post == null) {
                return true;
            }
            PostVisibility visibility = post.getVisibility() == null ? PostVisibility.PUBLIC : post.getVisibility();
            if (visibility == PostVisibility.PUBLIC) {
                return true;
            }
            if (visibility == PostVisibility.PRIVATE) {
                return post.getUser() != null && userId.equals(post.getUser().getId());
            }
            Long authorId = post.getUser() != null ? post.getUser().getId() : postAuthorId;
            if (authorId == null) {
                return false;
            }
            return friendRequestRepository.existsAcceptedFriendship(
                    authorId,
                    userId,
                    FriendRequestStatus.ACCEPTED
            );
        } catch (Exception ex) {
            log.debug("Could not evaluate post visibility: {}", ex.getMessage());
            return false;
        }
    }

    private Map<Long, NotificationPreference> loadPreferences(Set<Long> userIds, NotificationType type) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, NotificationPreference> result = new LinkedHashMap<>();
        try {
            List<NotificationPreference> preferences =
                    notificationPreferenceRepository.findByUserIdInAndNotificationType(userIds, type);
            if (preferences != null) {
                for (NotificationPreference preference : preferences) {
                    if (preference.getUser() != null && preference.getUser().getId() != null) {
                        result.put(preference.getUser().getId(), preference);
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Could not load notification preferences: {}", ex.getMessage());
        }
        return result;
    }

    private PushMessage buildPushMessage(
            NotificationType type,
            String title,
            String body,
            Long referenceId,
            Map<String, Object> data,
            Notification saved
    ) {
        String icon = null;
        String tag = null;
        if (type == NotificationType.CHAT_MESSAGE) {
            Object avatar = data != null ? data.get("senderAvatar") : null;
            if (avatar instanceof String avatarUrl && !avatarUrl.isBlank()) {
                icon = avatarUrl;
            }
            Long conversationId = extractLong(data, "conversationId", referenceId);
            if (conversationId != null) {
                tag = "chat-" + conversationId;
            } else {
                tag = "chat";
            }
        }
        return PushMessage.builder()
                .title(title)
                .body(body)
                .url(buildTargetUrl(type, referenceId, data))
                .icon(icon)
                .tag(tag)
                .type(type)
                .notificationId(saved != null ? saved.getId() : null)
                .data(data)
                .build();
    }

    private Long extractLong(Map<String, Object> data, String key, Long fallback) {
        if (data != null && data.get(key) instanceof Number number) {
            return number.longValue();
        }
        return fallback;
    }

    private String buildTargetUrl(NotificationType type, Long referenceId, Map<String, Object> data) {
        Long postId = referenceId;
        if (data != null && data.get("postId") instanceof Number number) {
            postId = number.longValue();
        }
        return switch (type) {
            case FRIEND_POST, POST_LIKE, POST_COMMENT, COMMENT_REPLY, MENTION, POST_SHARE, FRIEND_SHARE ->
                    postId != null ? "/posts/" + postId : "/";
            case CHAT_MESSAGE -> {
                Long conversationId = extractLong(data, "conversationId", referenceId);
                yield conversationId != null ? "/messages/" + conversationId : "/messages";
            }
            case FRIEND_REQUEST, FRIEND_ACCEPTED -> "/";
        };
    }

    private String defaultTitle(NotificationType type, User actor) {
        String name = displayName(actor);
        return switch (type) {
            case FRIEND_POST -> "New post from " + name;
            case FRIEND_SHARE -> name + " shared a post";
            case POST_LIKE -> "New like";
            case POST_COMMENT -> "New comment";
            case COMMENT_REPLY -> "New reply";
            case MENTION -> "You were mentioned";
            case POST_SHARE -> "Post shared";
            case FRIEND_REQUEST -> "New friend request";
            case FRIEND_ACCEPTED -> "Friend request accepted";
            case CHAT_MESSAGE -> "New message";
        };
    }

    private String defaultBody(NotificationType type, User actor) {
        String name = displayName(actor);
        return switch (type) {
            case FRIEND_POST -> name + " published a new post.";
            case FRIEND_SHARE -> name + " shared a post.";
            case POST_LIKE -> name + " liked your post.";
            case POST_COMMENT -> name + " commented on your post.";
            case COMMENT_REPLY -> name + " replied to your comment.";
            case MENTION -> name + " mentioned you in a comment.";
            case POST_SHARE -> name + " shared your post.";
            case FRIEND_REQUEST -> name + " sent you a friend request.";
            case FRIEND_ACCEPTED -> name + " accepted your friend request.";
            case CHAT_MESSAGE -> name + " sent you a message.";
        };
    }

    private String postSnippet(Post post, User author) {
        if (post == null) {
            return displayName(author) + " published a new post.";
        }
        String title = sanitizeText(post.getTitle(), 80);
        String content = sanitizeText(post.getContent(), 100);
        if (title != null && !title.isEmpty() && content != null && !content.isEmpty()) {
            return "\"" + title + "\" — " + content;
        }
        if (content != null && !content.isEmpty()) {
            return content;
        }
        if (title != null && !title.isEmpty()) {
            return "\"" + title + "\"";
        }
        return displayName(author) + " published a new post.";
    }

    private NotificationResponse toResponse(Notification notification) {
        User actor = notification.getActor();
        AuthorResponse actorResponse = null;
        if (actor != null) {
            actorResponse = new AuthorResponse(
                    actor.getId(),
                    actor.getFullName(),
                    actor.getNickname(),
                    actor.getProfile(),
                    actor.isVerified()
            );
        }

        return NotificationResponse.builder()
                .id(notification.getId())
                .actor(actorResponse)
                .type(notification.getType())
                .referenceId(notification.getReferenceId())
                .title(notification.getTitle())
                .body(notification.getBody())
                .data(deserializeData(notification.getData()))
                .read(notification.isRead())
                .createdAt(notification.getCreatedAt())
                .build();
    }

    private String serializeData(Map<String, Object> data) {
        if (data == null || data.isEmpty() || objectMapper == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception ex) {
            log.debug("Could not serialize notification data: {}", ex.getMessage());
            return null;
        }
    }

    private Map<String, Object> deserializeData(String data) {
        if (data == null || data.isBlank() || objectMapper == null) {
            return null;
        }
        try {
            return objectMapper.readValue(data, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception ex) {
            log.debug("Could not parse notification data: {}", ex.getMessage());
            return null;
        }
    }

    private void validatePushEndpoint(String endpoint) {
        if (endpoint == null || endpoint.isEmpty() || endpoint.length() > 1000) {
            throw new CustomMessageException("Push endpoint is invalid.", HttpStatus.BAD_REQUEST.value());
        }
        try {
            URI uri = URI.create(endpoint);
            if (uri.getScheme() == null
                    || !uri.getScheme().equalsIgnoreCase("https")
                    || uri.getHost() == null) {
                throw new CustomMessageException("Push endpoint is invalid.", HttpStatus.BAD_REQUEST.value());
            }
        } catch (IllegalArgumentException ex) {
            throw new CustomMessageException("Push endpoint is invalid.", HttpStatus.BAD_REQUEST.value());
        }
    }

    private String normalizeDedupeKey(String dedupeKey) {
        if (dedupeKey == null) {
            return null;
        }
        String trimmed = dedupeKey.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return truncate(trimmed, 255);
    }

    private String sanitizeText(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String cleaned = value
                .replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", " ")
                .replace('<', ' ')
                .replace('>', ' ')
                .replaceAll("\\s+", " ")
                .trim();
        if (cleaned.length() > maxLength) {
            return cleaned.substring(0, Math.max(0, maxLength - 1)).trim() + "…";
        }
        return cleaned;
    }

    private String snippet(String value, int maxLength) {
        String sanitized = sanitizeText(value, maxLength);
        return sanitized == null ? "" : sanitized;
    }

    private String displayName(User user) {
        if (user == null) {
            return "Someone";
        }
        String nickname = user.getNickname();
        if (nickname != null && !nickname.isBlank()) {
            return nickname.trim().replaceFirst("^@+", "");
        }
        String fullName = user.getFullName();
        return fullName == null || fullName.isBlank() ? "Someone" : fullName.trim();
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
