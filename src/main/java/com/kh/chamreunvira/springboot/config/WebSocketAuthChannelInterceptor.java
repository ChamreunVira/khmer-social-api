package com.kh.chamreunvira.springboot.config;

import com.kh.chamreunvira.springboot.jwt.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || !StompCommand.CONNECT.equals(accessor.getCommand())) {
            return message;
        }

        String token = extractBearerToken(accessor);
        if (token == null || token.isBlank()) {
            throw new MessagingException("Unauthorized WebSocket connection: missing token");
        }

        try {
            String email = jwtService.extractEmail(token);
            if (email == null || email.isBlank()) {
                throw new MessagingException("Unauthorized WebSocket connection: invalid token");
            }
            UserDetails userDetails = userDetailsService.loadUserByUsername(email);
            if (!jwtService.isTokenValid(token, userDetails)) {
                throw new MessagingException("Unauthorized WebSocket connection: expired or invalid token");
            }

            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    userDetails,
                    null,
                    userDetails.getAuthorities()
            );
            accessor.setUser(authentication);
            return message;
        } catch (MessagingException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Rejected WebSocket STOMP CONNECT frame: {}", ex.getMessage());
            throw new MessagingException("Unauthorized WebSocket connection", ex);
        }
    }

    private String extractBearerToken(StompHeaderAccessor accessor) {
        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        String fallbackHeader = accessor.getFirstNativeHeader("token");
        if (fallbackHeader != null && !fallbackHeader.isBlank()) {
            return fallbackHeader.trim();
        }
        return null;
    }
}
