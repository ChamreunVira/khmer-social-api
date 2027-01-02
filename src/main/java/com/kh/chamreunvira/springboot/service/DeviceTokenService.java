package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.DeviceTokenRequest;
import com.kh.chamreunvira.springboot.model.DeviceToken;

import java.util.Collection;
import java.util.List;

public interface DeviceTokenService {

    void registerToken(DeviceTokenRequest request);

    void unregisterToken(String token);

    List<DeviceToken> getActiveTokensForUser(Long userId);

    List<DeviceToken> getActiveTokensForUsers(Collection<Long> userIds);

    void deactivateInvalidTokens(Collection<String> tokens);

    void touchLastUsed(Collection<String> tokens);
}
