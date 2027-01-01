package com.kh.chamreunvira.springboot.config;

import com.kh.chamreunvira.springboot.repository.NotificationRepository;
import com.kh.chamreunvira.springboot.repository.PushSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Configuration
@EnableScheduling
public class SchedulingConfig {
}

@Slf4j
@Component
@RequiredArgsConstructor
class NotificationCleanupJob {

    private static final Duration NOTIFICATION_RETENTION = Duration.ofDays(180);
    private static final Duration STALE_SUBSCRIPTION_AGE = Duration.ofDays(90);

    private final NotificationRepository notificationRepository;
    private final PushSubscriptionRepository pushSubscriptionRepository;

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void cleanupExpiredData() {
        Instant now = Instant.now();
        try {
            int notifications = notificationRepository.deleteByCreatedAtBefore(now.minus(NOTIFICATION_RETENTION));
            int subscriptions = pushSubscriptionRepository.deleteByUpdatedAtBefore(now.minus(STALE_SUBSCRIPTION_AGE));
            if (notifications > 0 || subscriptions > 0) {
                log.info("Notification cleanup removed {} old notifications and {} stale push subscriptions.",
                        notifications, subscriptions);
            }
        } catch (Exception ex) {
            log.warn("Notification cleanup job failed: {}", ex.getMessage());
        }
    }
}
