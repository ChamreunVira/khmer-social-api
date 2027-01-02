package com.kh.chamreunvira.springboot.service.impl;

import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import com.google.firebase.messaging.WebpushConfig;
import com.google.firebase.messaging.WebpushFcmOptions;
import com.kh.chamreunvira.springboot.config.PushProperties;
import com.kh.chamreunvira.springboot.service.DeviceTokenService;
import com.kh.chamreunvira.springboot.service.FcmPushService;
import com.kh.chamreunvira.springboot.service.push.PushMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Delivers background Web Push messages via Firebase Cloud Messaging (FCM).
 * Sends data-only messages so the Service Worker controls rendering, icon
 * fallback, grouping, and foreground deduplication.
 */
@Slf4j
@Service
public class FcmPushServiceImpl implements FcmPushService {

    private static final int MAX_BATCH_SIZE = 500;
    private static final int MAX_RETRY_ATTEMPTS = 2;

    private final ObjectProvider<FirebaseMessaging> firebaseMessagingProvider;
    private final DeviceTokenService deviceTokenService;
    private final PushProperties pushProperties;

    public FcmPushServiceImpl(
            ObjectProvider<FirebaseMessaging> firebaseMessagingProvider,
            DeviceTokenService deviceTokenService,
            PushProperties pushProperties
    ) {
        this.firebaseMessagingProvider = firebaseMessagingProvider;
        this.deviceTokenService = deviceTokenService;
        this.pushProperties = pushProperties;
    }

    @Override
    public boolean isConfigured() {
        return firebaseMessagingProvider.getIfAvailable() != null;
    }

    @Override
    public void sendToTokens(List<String> tokens, PushMessage message) {
        FirebaseMessaging messaging = firebaseMessagingProvider.getIfAvailable();
        if (messaging == null || tokens == null || tokens.isEmpty() || message == null) {
            return;
        }

        Map<String, String> data = buildDataPayload(message);
        String link = message.getUrl() != null && !message.getUrl().isBlank() ? message.getUrl() : "/";
        WebpushConfig webpushConfig = buildWebpushConfig(link);

        List<String> distinctTokens = tokens.stream()
                .filter(t -> t != null && !t.isBlank())
                .distinct()
                .toList();

        for (int i = 0; i < distinctTokens.size(); i += MAX_BATCH_SIZE) {
            List<String> batch = distinctTokens.subList(i, Math.min(i + MAX_BATCH_SIZE, distinctTokens.size()));
            sendBatchWithRetry(messaging, batch, data, webpushConfig);
        }
    }

    private void sendBatchWithRetry(
            FirebaseMessaging messaging,
            List<String> initialBatch,
            Map<String, String> data,
            WebpushConfig webpushConfig
    ) {
        List<String> pending = new ArrayList<>(initialBatch);
        List<String> succeeded = new ArrayList<>();
        List<String> invalid = new ArrayList<>();

        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS && !pending.isEmpty(); attempt++) {
            MulticastMessage multicast = MulticastMessage.builder()
                    .addAllTokens(pending)
                    .putAllData(data)
                    .setWebpushConfig(webpushConfig)
                    .build();

            List<String> retryable = new ArrayList<>();
            try {
                BatchResponse response = messaging.sendEachForMulticast(multicast);
                List<SendResponse> responses = response.getResponses();
                for (int idx = 0; idx < responses.size(); idx++) {
                    SendResponse sendResponse = responses.get(idx);
                    String token = pending.get(idx);
                    if (sendResponse.isSuccessful()) {
                        succeeded.add(token);
                        continue;
                    }
                    FirebaseMessagingException ex = sendResponse.getException();
                    MessagingErrorCode errorCode = ex != null ? ex.getMessagingErrorCode() : null;
                    if (isPermanentTokenError(errorCode)) {
                        invalid.add(token);
                        log.info("Deactivating invalid FCM token (errorCode={})", errorCode);
                    } else if (isTransientError(errorCode)) {
                        retryable.add(token);
                        log.debug("Transient FCM failure (attempt={}, errorCode={})", attempt, errorCode);
                    } else {
                        log.warn("FCM send failed (errorCode={}): {}", errorCode, ex != null ? ex.getMessage() : "unknown");
                    }
                }
            } catch (Exception ex) {
                log.warn("FCM multicast send failed on attempt {}: {}", attempt, ex.getMessage());
                if (attempt < MAX_RETRY_ATTEMPTS) {
                    retryable.addAll(pending);
                }
            }

            pending = retryable;
            if (!pending.isEmpty() && attempt < MAX_RETRY_ATTEMPTS) {
                try {
                    Thread.sleep(250L * attempt);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        if (!invalid.isEmpty()) {
            deviceTokenService.deactivateInvalidTokens(invalid);
        }
        if (!succeeded.isEmpty()) {
            deviceTokenService.touchLastUsed(succeeded);
        }
    }

    private Map<String, String> buildDataPayload(PushMessage message) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("title", message.getTitle() == null ? "khsocial" : message.getTitle());
        data.put("body", message.getBody() == null ? "" : message.getBody());
        data.put("url", message.getUrl() == null ? "/" : message.getUrl());
        data.put("icon", message.getIcon() == null ? pushProperties.getIcon() : message.getIcon());
        data.put("badge", pushProperties.getIcon());
        if (message.getType() != null) {
            data.put("type", message.getType().name());
        }
        if (message.getNotificationId() != null) {
            data.put("notificationId", String.valueOf(message.getNotificationId()));
        }
        if (message.getTag() != null) {
            data.put("tag", message.getTag());
        } else if (message.getNotificationId() != null) {
            data.put("tag", "khsocial-notification-" + message.getNotificationId());
        } else if (message.getType() != null) {
            data.put("tag", "khsocial-" + message.getType().name().toLowerCase());
        }
        if (message.getData() != null) {
            for (Map.Entry<String, Object> entry : message.getData().entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && !data.containsKey(entry.getKey())) {
                    data.put(entry.getKey(), String.valueOf(entry.getValue()));
                }
            }
        }
        return data;
    }

    private WebpushConfig buildWebpushConfig(String link) {
        long ttl = Math.max(0, pushProperties.getTtlSeconds());
        WebpushConfig.Builder builder = WebpushConfig.builder()
                .putHeader("TTL", String.valueOf(ttl))
                .putHeader("Urgency", "normal");
        if (link.startsWith("https://")) {
            builder.setFcmOptions(WebpushFcmOptions.withLink(link));
        }
        return builder.build();
    }

    private boolean isPermanentTokenError(MessagingErrorCode code) {
        return code == MessagingErrorCode.UNREGISTERED
                || code == MessagingErrorCode.INVALID_ARGUMENT
                || code == MessagingErrorCode.SENDER_ID_MISMATCH;
    }

    private boolean isTransientError(MessagingErrorCode code) {
        return code == MessagingErrorCode.UNAVAILABLE
                || code == MessagingErrorCode.INTERNAL
                || code == MessagingErrorCode.QUOTA_EXCEEDED;
    }
}
