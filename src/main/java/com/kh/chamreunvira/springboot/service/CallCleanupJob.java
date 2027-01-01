package com.kh.chamreunvira.springboot.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Expires unanswered invitations and ends abandoned calls so call history
 * and room state stay consistent even if a client disconnects abruptly.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CallCleanupJob {

    private final CallService callService;

    @Scheduled(fixedDelay = 15_000L)
    public void cleanup() {
        try {
            callService.cleanupExpiredCalls();
        } catch (Exception ex) {
            log.warn("Call cleanup job failed: {}", ex.getMessage());
        }
    }
}
