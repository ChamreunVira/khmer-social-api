package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.NotificationPreferenceResponse;
import com.kh.chamreunvira.springboot.dto.UpdateNotificationPreferencesRequest;
import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.model.NotificationPreference;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.NotificationPreferenceRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.NotificationPreferenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationPreferenceServiceImpl implements NotificationPreferenceService {

    private final NotificationPreferenceRepository preferenceRepository;
    private final AuthService authService;

    @Override
    @Transactional(readOnly = true)
    public List<NotificationPreferenceResponse> getMyPreferences() {
        User user = authService.getCurrentUser();
        return toResponses(preferenceRepository.findByUserId(user.getId()));
    }

    @Override
    @Transactional
    public List<NotificationPreferenceResponse> updateMyPreferences(
            UpdateNotificationPreferencesRequest request
    ) {
        User user = authService.getCurrentUser();
        Map<NotificationType, NotificationPreference> existing = new EnumMap<>(NotificationType.class);
        for (NotificationPreference preference : preferenceRepository.findByUserId(user.getId())) {
            existing.put(preference.getNotificationType(), preference);
        }

        List<NotificationPreference> toSave = new ArrayList<>();
        for (UpdateNotificationPreferencesRequest.PreferenceItem item : request.getPreferences()) {
            NotificationPreference preference = existing.get(item.getNotificationType());
            if (preference == null) {
                preference = NotificationPreference.builder()
                        .user(user)
                        .notificationType(item.getNotificationType())
                        .build();
            }
            preference.setInAppEnabled(Boolean.TRUE.equals(item.getInAppEnabled()));
            preference.setPushEnabled(Boolean.TRUE.equals(item.getPushEnabled()));
            toSave.add(preference);
        }
        if (!toSave.isEmpty()) {
            preferenceRepository.saveAll(toSave);
        }
        return toResponses(preferenceRepository.findByUserId(user.getId()));
    }

    private List<NotificationPreferenceResponse> toResponses(List<NotificationPreference> stored) {
        Map<NotificationType, NotificationPreference> map = new EnumMap<>(NotificationType.class);
        for (NotificationPreference preference : stored) {
            map.put(preference.getNotificationType(), preference);
        }
        List<NotificationPreferenceResponse> responses = new ArrayList<>();
        for (NotificationType type : NotificationType.values()) {
            NotificationPreference preference = map.get(type);
            responses.add(NotificationPreferenceResponse.builder()
                    .notificationType(type)
                    .inAppEnabled(preference == null || preference.isInAppEnabled())
                    .pushEnabled(preference == null || preference.isPushEnabled())
                    .build());
        }
        return responses;
    }
}
