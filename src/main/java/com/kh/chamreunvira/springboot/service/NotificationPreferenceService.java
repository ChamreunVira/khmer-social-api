package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.NotificationPreferenceResponse;
import com.kh.chamreunvira.springboot.dto.UpdateNotificationPreferencesRequest;

import java.util.List;

public interface NotificationPreferenceService {

    List<NotificationPreferenceResponse> getMyPreferences();

    List<NotificationPreferenceResponse> updateMyPreferences(UpdateNotificationPreferencesRequest request);
}
