package com.kh.chamreunvira.springboot.event;

import com.kh.chamreunvira.springboot.service.UserPresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

@Component
@RequiredArgsConstructor
public class UserPresenceEventListener {

    private final UserPresenceService userPresenceService;

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal user = accessor.getUser() != null ? accessor.getUser() : event.getUser();
        if (user == null || accessor.getSessionId() == null) {
            return;
        }
        userPresenceService.userConnected(accessor.getSessionId(), user.getName());
    }

    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        userPresenceService.userDisconnected(event.getSessionId());
    }
}
