package com.kh.chamreunvira.springboot.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kh.chamreunvira.springboot.config.PushProperties;
import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.model.DeviceToken;
import com.kh.chamreunvira.springboot.model.NotificationPreference;
import com.kh.chamreunvira.springboot.model.PushSubscription;
import com.kh.chamreunvira.springboot.repository.NotificationPreferenceRepository;
import com.kh.chamreunvira.springboot.repository.PushSubscriptionRepository;
import com.kh.chamreunvira.springboot.service.DeviceTokenService;
import com.kh.chamreunvira.springboot.service.FcmPushService;
import com.kh.chamreunvira.springboot.service.PushNotificationService;
import com.kh.chamreunvira.springboot.service.push.PushMessage;
import com.kh.chamreunvira.springboot.service.push.WebPushClient;
import com.kh.chamreunvira.springboot.service.push.WebPushResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PushNotificationServiceImpl implements PushNotificationService {

    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final DeviceTokenService deviceTokenService;
    private final FcmPushService fcmPushService;
    private final WebPushClient webPushClient;
    private final PushProperties pushProperties;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    @Async("notificationExecutor")
    @Override
    public void send(Long recipientId, NotificationType type, PushMessage message) {
        if (recipientId == null || message == null) {
            return;
        }
        if (!isPushEnabled(recipientId, type)) {
            return;
        }
        if (fcmPushService != null && fcmPushService.isConfigured()) {
            List<String> tokens = deviceTokenService.getActiveTokensForUser(recipientId).stream()
                    .map(DeviceToken::getToken)
                    .toList();
            if (!tokens.isEmpty()) {
                fcmPushService.sendToTokens(tokens, message);
            }
            return;
        }
        List<PushSubscription> subscriptions = pushSubscriptionRepository.findByUserId(recipientId);
        deliver(subscriptions, message);
    }

    @Async("notificationExecutor")
    @Override
    public void sendBulk(Map<Long, PushMessage> messagesByRecipient, NotificationType type) {
        if (messagesByRecipient == null || messagesByRecipient.isEmpty()) {
            return;
        }
        Set<Long> eligibleUserIds = filterPushEnabledUsers(messagesByRecipient.keySet(), type);
        if (eligibleUserIds.isEmpty()) {
            return;
        }
        if (fcmPushService != null && fcmPushService.isConfigured()) {
            List<DeviceToken> activeTokens = deviceTokenService.getActiveTokensForUsers(eligibleUserIds);
            Map<Long, List<String>> tokensByUser = new HashMap<>();
            for (DeviceToken deviceToken : activeTokens) {
                Long userId = deviceToken.getUser() != null ? deviceToken.getUser().getId() : null;
                if (userId == null || !eligibleUserIds.contains(userId)) {
                    continue;
                }
                tokensByUser.computeIfAbsent(userId, key -> new ArrayList<>()).add(deviceToken.getToken());
            }
            for (Map.Entry<Long, List<String>> entry : tokensByUser.entrySet()) {
                PushMessage message = messagesByRecipient.get(entry.getKey());
                if (message != null) {
                    fcmPushService.sendToTokens(entry.getValue(), message);
                }
            }
            return;
        }
        List<PushSubscription> subscriptions = pushSubscriptionRepository.findByUserIdIn(eligibleUserIds);
        Map<Long, List<PushSubscription>> byUser = new HashMap<>();
        for (PushSubscription subscription : subscriptions) {
            Long userId = subscription.getUser() != null ? subscription.getUser().getId() : null;
            if (userId == null || !eligibleUserIds.contains(userId)) {
                continue;
            }
            byUser.computeIfAbsent(userId, key -> new ArrayList<>()).add(subscription);
        }
        for (Map.Entry<Long, List<PushSubscription>> entry : byUser.entrySet()) {
            PushMessage message = messagesByRecipient.get(entry.getKey());
            if (message != null) {
                deliver(entry.getValue(), message);
            }
        }
    }

    private boolean isPushEnabled(Long recipientId, NotificationType type) {
        if (type == null) {
            return true;
        }
        return notificationPreferenceRepository
                .findByUserIdAndNotificationType(recipientId, type)
                .map(NotificationPreference::isPushEnabled)
                .orElse(true);
    }

    private Set<Long> filterPushEnabledUsers(Set<Long> userIds, NotificationType type) {
        if (type == null) {
            return new HashSet<>(userIds);
        }
        List<NotificationPreference> preferences =
                notificationPreferenceRepository.findByUserIdInAndNotificationType(userIds, type);
        Set<Long> disabled = new HashSet<>();
        for (NotificationPreference preference : preferences) {
            if (!preference.isPushEnabled() && preference.getUser() != null) {
                disabled.add(preference.getUser().getId());
            }
        }
        Set<Long> eligible = new HashSet<>(userIds);
        eligible.removeAll(disabled);
        return eligible;
    }

    private void deliver(List<PushSubscription> subscriptions, PushMessage message) {
        if (subscriptions == null || subscriptions.isEmpty()) {
            return;
        }
        if (!webPushClient.isConfigured()) {
            log.debug("Skipping Web Push delivery because VAPID keys are not configured.");
            return;
        }
        String payload;
        try {
            payload = buildPayload(message);
        } catch (JsonProcessingException ex) {
            log.warn("Unable to serialize push payload: {}", ex.getMessage());
            return;
        }

        List<PushSubscription> succeeded = new ArrayList<>();
        List<String> invalidEndpoints = new ArrayList<>();
        for (PushSubscription subscription : subscriptions) {
            WebPushResult result = webPushClient.sendWithRetry(subscription, payload);
            switch (result.outcome()) {
                case SUCCESS -> {
                    subscription.setUpdatedAt(Instant.now());
                    succeeded.add(subscription);
                }
                case INVALID_SUBSCRIPTION -> {
                    invalidEndpoints.add(subscription.getEndpoint());
                    log.info("Removing invalid push subscription id={} status={}",
                            subscription.getId(), result.statusCode());
                }
                case TRANSIENT_FAILURE -> log.warn(
                        "Push delivery temporarily failed for subscription id={} status={}: {}",
                        subscription.getId(), result.statusCode(), result.message());
                case CONFIGURATION_ERROR -> {
                    return;
                }
            }
        }

        if (!invalidEndpoints.isEmpty() || !succeeded.isEmpty()) {
            transactionTemplate.executeWithoutResult(status -> {
                if (!invalidEndpoints.isEmpty()) {
                    pushSubscriptionRepository.deleteByEndpointIn(invalidEndpoints);
                }
                if (!succeeded.isEmpty()) {
                    pushSubscriptionRepository.saveAll(succeeded);
                }
            });
        }
    }

    private String buildPayload(PushMessage message) throws JsonProcessingException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", message.getTitle() == null ? "khsocial" : message.getTitle());
        payload.put("body", message.getBody() == null ? "" : message.getBody());
        payload.put("url", message.getUrl() == null ? "/" : message.getUrl());
        payload.put("icon", message.getIcon() == null ? pushProperties.getIcon() : message.getIcon());
        payload.put("badge", pushProperties.getIcon());
        if (message.getType() != null) {
            payload.put("type", message.getType().name());
        }
        if (message.getNotificationId() != null) {
            payload.put("notificationId", message.getNotificationId());
        }
        if (message.getTag() != null) {
            payload.put("tag", message.getTag());
        } else if (message.getNotificationId() != null) {
            payload.put("tag", "notification-" + message.getNotificationId());
        } else if (message.getType() != null) {
            payload.put("tag", "notification-" + message.getType().name().toLowerCase());
        }
        if (message.getData() != null && !message.getData().isEmpty()) {
            payload.put("data", message.getData());
            // Surface chat metadata at the top level too so service workers can
            // display sender details/grouping without digging into nested data.
            copyIfPresent(message.getData(), payload, "conversationId");
            copyIfPresent(message.getData(), payload, "senderName");
            copyIfPresent(message.getData(), payload, "senderAvatar");
            copyIfPresent(message.getData(), payload, "messageType");
            copyIfPresent(message.getData(), payload, "preview");
            copyIfPresent(message.getData(), payload, "groupKey");
        }
        return objectMapper.writeValueAsString(payload);
    }

    private void copyIfPresent(Map<String, Object> data, Map<String, Object> payload, String key) {
        Object value = data.get(key);
        if (value != null) {
            payload.put(key, value);
        }
    }
}
