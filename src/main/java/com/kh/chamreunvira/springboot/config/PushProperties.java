package com.kh.chamreunvira.springboot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.push")
public class PushProperties {

    private boolean enabled = true;
    private String publicKey = "";
    private String privateKey = "";
    private String subject = "mailto:admin@khsocial.com";
    private long ttlSeconds = 86400;
    private String icon = "/icons/icon-192.png";
}
