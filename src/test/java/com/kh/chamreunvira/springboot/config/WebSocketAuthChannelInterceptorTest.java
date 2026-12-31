package com.kh.chamreunvira.springboot.config;

import com.kh.chamreunvira.springboot.jwt.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebSocketAuthChannelInterceptorTest {

    @Mock
    private JwtService jwtService;
    @Mock
    private UserDetailsService userDetailsService;
    @Mock
    private MessageChannel messageChannel;

    @InjectMocks
    private WebSocketAuthChannelInterceptor interceptor;

    @Test
    void connectWithoutToken_isRejected() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThrows(MessagingException.class, () -> interceptor.preSend(message, messageChannel));
        verifyNoInteractions(jwtService, userDetailsService);
    }

    @Test
    void connectWithInvalidToken_isRejected() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer bad-token");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        UserDetails userDetails = new User("bob@example.com", "pw", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        when(jwtService.extractEmail("bad-token")).thenReturn("bob@example.com");
        when(userDetailsService.loadUserByUsername("bob@example.com")).thenReturn(userDetails);
        when(jwtService.isTokenValid("bad-token", userDetails)).thenReturn(false);

        assertThrows(MessagingException.class, () -> interceptor.preSend(message, messageChannel));
        assertNull(accessor.getUser());
    }

    @Test
    void connectWithValidToken_setsAuthenticatedPrincipal() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer good-token");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        UserDetails userDetails = new User("alice@example.com", "pw", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        when(jwtService.extractEmail("good-token")).thenReturn("alice@example.com");
        when(userDetailsService.loadUserByUsername("alice@example.com")).thenReturn(userDetails);
        when(jwtService.isTokenValid("good-token", userDetails)).thenReturn(true);

        interceptor.preSend(message, messageChannel);

        assertNotNull(accessor.getUser());
        assertEquals("alice@example.com", accessor.getUser().getName());
    }

    @Test
    void nonConnectFrame_passesThroughWithoutAuthCheck() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/user/queue/notifications");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, messageChannel);

        assertSame(message, result);
        verifyNoInteractions(jwtService, userDetailsService);
    }
}
