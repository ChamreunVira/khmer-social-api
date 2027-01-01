package com.kh.chamreunvira.springboot.service.push;

import com.kh.chamreunvira.springboot.enumz.NotificationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PushMessage {

    private String title;
    private String body;
    private String url;
    private String icon;
    private String tag;
    private NotificationType type;
    private Long notificationId;
    private Map<String, Object> data;
}
