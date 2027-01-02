package com.kh.chamreunvira.springboot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.firebase")
public class FirebaseProperties {

    private boolean enabled = true;
    private String projectId = "";
    /**
     * Absolute or relative filesystem path to the Firebase Admin service account JSON.
     * Never commit the JSON file to source control.
     */
    private String credentialsPath = "";
    /**
     * Optional raw JSON string of the Firebase Admin service account credentials.
     * Useful on PaaS hosts like Render where secret env vars are easier than mounted files.
     */
    private String credentialsJson = "";
}
