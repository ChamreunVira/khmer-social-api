package com.kh.chamreunvira.springboot.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Initializes the Firebase Admin SDK exactly once when server-side credentials
 * are configured. When credentials are absent, startup continues normally and
 * FCM delivery degrades gracefully to a no-op.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class FirebaseConfig {

    private final FirebaseProperties firebaseProperties;

    @Bean
    public FirebaseMessaging firebaseMessaging() {
        if (!firebaseProperties.isEnabled()) {
            log.info("Firebase Admin SDK is disabled via configuration.");
            return null;
        }

        try {
            FirebaseApp app = getOrInitializeApp();
            if (app == null) {
                log.info("Firebase Admin SDK credentials not configured; FCM delivery is disabled.");
                return null;
            }
            return FirebaseMessaging.getInstance(app);
        } catch (Exception ex) {
            log.error("Failed to initialize Firebase Admin SDK; FCM delivery is disabled: {}", ex.getMessage());
            return null;
        }
    }

    private FirebaseApp getOrInitializeApp() throws IOException {
        List<FirebaseApp> existingApps = FirebaseApp.getApps();
        if (!existingApps.isEmpty()) {
            return existingApps.getFirst();
        }

        GoogleCredentials credentials = loadCredentials();
        if (credentials == null) {
            return null;
        }

        FirebaseOptions.Builder builder = FirebaseOptions.builder()
                .setCredentials(credentials);
        if (isNotBlank(firebaseProperties.getProjectId())) {
            builder.setProjectId(firebaseProperties.getProjectId().trim());
        }

        FirebaseApp app = FirebaseApp.initializeApp(builder.build());
        log.info("Firebase Admin SDK initialized for project '{}'.", app.getOptions().getProjectId());
        return app;
    }

    private GoogleCredentials loadCredentials() throws IOException {
        if (isNotBlank(firebaseProperties.getCredentialsJson())) {
            try (InputStream stream = new ByteArrayInputStream(
                    firebaseProperties.getCredentialsJson().trim().getBytes(StandardCharsets.UTF_8)
            )) {
                return GoogleCredentials.fromStream(stream);
            }
        }
        if (isNotBlank(firebaseProperties.getCredentialsPath())) {
            try (InputStream stream = new FileInputStream(firebaseProperties.getCredentialsPath().trim())) {
                return GoogleCredentials.fromStream(stream);
            }
        }
        return null;
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
