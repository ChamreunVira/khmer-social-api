package com.kh.chamreunvira.springboot.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ActiveConversationServiceTest {

    private final ActiveConversationService service = new ActiveConversationService();

    @Test
    void tracksActiveConversationsPerUserAndSupportsMultipleDevices() {
        service.setActiveConversation(1L, 10L);
        service.setActiveConversation(1L, 11L);

        assertTrue(service.isActivelyViewing(1L, 10L));
        assertTrue(service.isActivelyViewing(1L, 11L));
        assertFalse(service.isActivelyViewing(1L, 12L));
        assertFalse(service.isActivelyViewing(2L, 10L));

        service.clearActiveConversation(1L, 10L);
        assertFalse(service.isActivelyViewing(1L, 10L));
        assertTrue(service.isActivelyViewing(1L, 11L));

        service.clearActiveConversation(1L, 11L);
        assertFalse(service.isActivelyViewing(1L, 11L));
        service.setActiveConversation(1L, 12L);
        service.clearActiveConversation(1L, null);
        assertFalse(service.isActivelyViewing(1L, 12L));
    }

    @Test
    void ignoresNullArguments() {
        service.setActiveConversation(null, 10L);
        service.setActiveConversation(1L, null);
        assertFalse(service.isActivelyViewing(null, 10L));
        assertFalse(service.isActivelyViewing(1L, null));
        service.clearActiveConversation(null, 10L);
    }
}
