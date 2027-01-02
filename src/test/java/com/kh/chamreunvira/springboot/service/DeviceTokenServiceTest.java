package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.DeviceTokenRequest;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.DeviceToken;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.DeviceTokenRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.impl.DeviceTokenServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeviceTokenServiceTest {

    @Mock
    private DeviceTokenRepository deviceTokenRepository;
    @Mock
    private AuthService authService;

    @InjectMocks
    private DeviceTokenServiceImpl deviceTokenService;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(1L);
        alice.setUsername("Alice");
        alice.setEmail("alice@example.com");

        bob = new User();
        bob.setId(2L);
        bob.setUsername("Bob");
        bob.setEmail("bob@example.com");
    }

    @Test
    void registerToken_rejectsBlankToken() {
        assertThrows(
                CustomMessageException.class,
                () -> deviceTokenService.registerToken(new DeviceTokenRequest("   ", "Chrome", "Chrome"))
        );
        verifyNoInteractions(deviceTokenRepository);
    }

    @Test
    void registerToken_reassignsSharedDeviceTokenToCurrentUser() {
        DeviceToken existing = DeviceToken.builder()
                .id(10L)
                .user(bob)
                .token("fcm-token-123")
                .active(false)
                .build();

        when(authService.getCurrentUser()).thenReturn(alice);
        when(deviceTokenRepository.findByToken("fcm-token-123")).thenReturn(Optional.of(existing));

        deviceTokenService.registerToken(new DeviceTokenRequest("fcm-token-123", "Chrome on Linux", "Chrome"));

        assertEquals(1L, existing.getUser().getId());
        assertTrue(existing.isActive());
        assertEquals("Chrome on Linux", existing.getDeviceName());
        assertEquals("Chrome", existing.getBrowser());
        assertNotNull(existing.getLastUsedAt());
        verify(deviceTokenRepository).save(existing);
    }

    @Test
    void unregisterToken_deletesScopedToCurrentUser() {
        when(authService.getCurrentUser()).thenReturn(alice);

        deviceTokenService.unregisterToken("fcm-token-123");

        verify(deviceTokenRepository).deleteByTokenAndUserId("fcm-token-123", 1L);
    }

    @Test
    void deactivateInvalidTokens_delegatesToRepository() {
        deviceTokenService.deactivateInvalidTokens(List.of("bad-1", "bad-2"));

        verify(deviceTokenRepository).deactivateByTokenIn(eq(List.of("bad-1", "bad-2")), any(Instant.class));
    }
}
