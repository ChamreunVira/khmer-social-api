package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.DeviceTokenRequest;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.DeviceToken;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.DeviceTokenRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.DeviceTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DeviceTokenServiceImpl implements DeviceTokenService {

    private final DeviceTokenRepository deviceTokenRepository;
    private final AuthService authService;

    @Override
    @Transactional
    public void registerToken(DeviceTokenRequest request) {
        if (request == null || request.getToken() == null || request.getToken().trim().isEmpty()) {
            throw new CustomMessageException("FCM device token is required.", HttpStatus.BAD_REQUEST.value());
        }

        User currentUser = authService.getCurrentUser();
        String tokenValue = request.getToken().trim();
        Instant now = Instant.now();

        DeviceToken entity = deviceTokenRepository.findByToken(tokenValue)
                .orElseGet(DeviceToken::new);

        // Always bind the token to the authenticated user so shared devices do not leak notifications.
        entity.setUser(currentUser);
        entity.setToken(tokenValue);
        entity.setActive(true);
        entity.setLastUsedAt(now);
        entity.setUpdatedAt(now);

        if (request.getDeviceName() != null && !request.getDeviceName().trim().isEmpty()) {
            entity.setDeviceName(truncate(request.getDeviceName().trim(), 255));
        }
        if (request.getBrowser() != null && !request.getBrowser().trim().isEmpty()) {
            entity.setBrowser(truncate(request.getBrowser().trim(), 100));
        }

        deviceTokenRepository.save(entity);
    }

    @Override
    @Transactional
    public void unregisterToken(String token) {
        User currentUser = authService.getCurrentUser();
        if (token == null || token.trim().isEmpty()) {
            return;
        }
        deviceTokenRepository.deleteByTokenAndUserId(token.trim(), currentUser.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeviceToken> getActiveTokensForUser(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return deviceTokenRepository.findByUserIdAndActiveTrue(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeviceToken> getActiveTokensForUsers(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return deviceTokenRepository.findByUserIdInAndActiveTrue(userIds);
    }

    @Override
    @Transactional
    public void deactivateInvalidTokens(Collection<String> tokens) {
        if (tokens == null || tokens.isEmpty()) {
            return;
        }
        deviceTokenRepository.deactivateByTokenIn(tokens, Instant.now());
    }

    @Override
    @Transactional
    public void touchLastUsed(Collection<String> tokens) {
        if (tokens == null || tokens.isEmpty()) {
            return;
        }
        deviceTokenRepository.touchLastUsedByTokenIn(tokens, Instant.now());
    }

    private String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
