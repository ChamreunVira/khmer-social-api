package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.service.push.PushMessage;

import java.util.List;

public interface FcmPushService {

    boolean isConfigured();

    void sendToTokens(List<String> tokens, PushMessage message);
}
