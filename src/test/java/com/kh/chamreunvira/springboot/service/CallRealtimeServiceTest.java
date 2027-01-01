package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.CallRealtimeEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CallRealtimeServiceTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Test
    void sendToUser_deliversToCallEventsQueue() {
        CallRealtimeService service = new CallRealtimeService(messagingTemplate);
        CallRealtimeEvent event = CallRealtimeEvent.builder()
                .eventType("CALL_INVITATION")
                .build();

        service.sendToUser("bob@example.com", event);

        verify(messagingTemplate).convertAndSendToUser(
                "bob@example.com",
                "/queue/call-events",
                event
        );
    }

    @Test
    void sendToUser_ignoresBlankRecipient() {
        CallRealtimeService service = new CallRealtimeService(messagingTemplate);

        service.sendToUser(" ", CallRealtimeEvent.builder().eventType("CALL_UPDATED").build());

        verifyNoInteractions(messagingTemplate);
    }
}
