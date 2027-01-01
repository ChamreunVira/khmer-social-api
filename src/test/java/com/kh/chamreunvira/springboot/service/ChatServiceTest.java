package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.ChatConversationMuteEvent;
import com.kh.chamreunvira.springboot.dto.ChatConversationRequest;
import com.kh.chamreunvira.springboot.dto.ChatConversationResponse;
import com.kh.chamreunvira.springboot.dto.ChatMessageResponse;
import com.kh.chamreunvira.springboot.dto.ChatReadReceiptEvent;
import com.kh.chamreunvira.springboot.dto.ChatUnreadSyncEvent;
import com.kh.chamreunvira.springboot.enumz.ChatConversationType;
import com.kh.chamreunvira.springboot.enumz.ChatMessageType;
import com.kh.chamreunvira.springboot.enumz.ListingCondition;
import com.kh.chamreunvira.springboot.enumz.ListingStatus;
import com.kh.chamreunvira.springboot.enumz.MarketplaceCategory;
import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import com.kh.chamreunvira.springboot.enumz.UploadFileType;
import com.kh.chamreunvira.springboot.event.ChatMessageSentEvent;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.ChatConversation;
import com.kh.chamreunvira.springboot.model.ChatConversationMute;
import com.kh.chamreunvira.springboot.model.ChatMessage;
import com.kh.chamreunvira.springboot.model.MarketplaceListing;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.ChatConversationMuteRepository;
import com.kh.chamreunvira.springboot.repository.ChatConversationRepository;
import com.kh.chamreunvira.springboot.repository.ChatMessageRepository;
import com.kh.chamreunvira.springboot.repository.MarketplaceListingRepository;
import com.kh.chamreunvira.springboot.repository.UserRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.impl.ChatServiceImpl;
import com.kh.chamreunvira.springboot.utils.UploadValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private ChatConversationRepository chatConversationRepository;
    @Mock
    private ChatConversationMuteRepository chatConversationMuteRepository;
    @Mock
    private ChatMessageRepository chatMessageRepository;
    @Mock
    private MarketplaceListingRepository marketplaceListingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthService authService;
    @Mock
    private StorageService storageService;
    @Mock
    private UploadValidator uploadValidator;
    @Mock
    private ChatRealtimeService chatRealtimeService;
    @Mock
    private UserPresenceService userPresenceService;
    @Mock
    private ActiveConversationService activeConversationService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private ChatServiceImpl chatService;

    private User seller;
    private User customer;
    private User thirdUser;
    private MarketplaceListing listing;

    @BeforeEach
    void setUp() {
        seller = user(1L, "Seller", "seller", "seller@example.com");
        customer = user(2L, "Customer", "customer", "customer@example.com");
        thirdUser = user(3L, "Third", "third", "third@example.com");

        listing = MarketplaceListing.builder()
                .id(10L)
                .seller(seller)
                .title("Used laptop")
                .description("Good condition")
                .price(new BigDecimal("350.00"))
                .currency("USD")
                .category(MarketplaceCategory.ELECTRONICS)
                .condition(ListingCondition.GOOD)
                .status(ListingStatus.ACTIVE)
                .location("Phnom Penh")
                .images(List.of("https://cdn/example/laptop.jpg"))
                .build();
    }

    @Test
    void openConversation_listingWithoutRecipient_createsCustomerToSellerMarketplaceChat() {
        when(authService.getCurrentUser()).thenReturn(customer);
        when(marketplaceListingRepository.findById(10L)).thenReturn(Optional.of(listing));
        when(chatConversationRepository.findByConversationKey("u1-2-l10")).thenReturn(Optional.empty());
        when(chatConversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> {
            ChatConversation conversation = inv.getArgument(0);
            conversation.setId(50L);
            conversation.setCreatedAt(Instant.now());
            return conversation;
        });

        ChatConversationResponse response = chatService.openConversation(
                ChatConversationRequest.builder().listingId(10L).build()
        );

        assertEquals(50L, response.getId());
        assertEquals(ChatConversationType.MARKETPLACE, response.getType());
        assertEquals(seller.getId(), response.getOtherParticipant().getUserId());
        assertEquals(10L, response.getListing().getId());

        ArgumentCaptor<ChatConversation> captor = ArgumentCaptor.forClass(ChatConversation.class);
        verify(chatConversationRepository).save(captor.capture());
        ChatConversation saved = captor.getValue();
        assertEquals("u1-2-l10", saved.getConversationKey());
        assertEquals(1L, saved.getParticipantOne().getId());
        assertEquals(2L, saved.getParticipantTwo().getId());
        assertEquals(10L, saved.getListing().getId());
    }

    @Test
    void openConversation_existingConversation_isReused() {
        ChatConversation existing = ChatConversation.builder()
                .id(77L)
                .type(ChatConversationType.DIRECT)
                .conversationKey("u1-2-direct")
                .participantOne(seller)
                .participantTwo(customer)
                .lastMessageAt(Instant.now())
                .createdAt(Instant.now())
                .build();
        when(authService.getCurrentUser()).thenReturn(customer);
        when(userRepository.findById(1L)).thenReturn(Optional.of(seller));
        when(chatConversationRepository.findByConversationKey("u1-2-direct")).thenReturn(Optional.of(existing));
        when(chatMessageRepository.countByConversationIdAndSenderIdNotAndReadAtIsNull(77L, 2L)).thenReturn(3L);

        ChatConversationResponse response = chatService.openConversation(
                ChatConversationRequest.builder().recipientId(1L).build()
        );

        assertEquals(77L, response.getId());
        assertEquals(ChatConversationType.DIRECT, response.getType());
        assertEquals(3L, response.getUnreadCount());
        verify(chatConversationRepository, never()).save(any());
    }

    @Test
    void openConversation_listingWithNonSellerRecipient_isRejected() {
        when(authService.getCurrentUser()).thenReturn(customer);
        when(marketplaceListingRepository.findById(10L)).thenReturn(Optional.of(listing));
        when(userRepository.findById(3L)).thenReturn(Optional.of(thirdUser));

        CustomMessageException ex = assertThrows(CustomMessageException.class, () ->
                chatService.openConversation(ChatConversationRequest.builder()
                        .listingId(10L)
                        .recipientId(3L)
                        .build())
        );

        assertEquals(400, ex.getStatus());
        assertTrue(ex.getMessage().contains("listing seller"));
    }

    @Test
    void openConversation_withSelf_isRejected() {
        when(authService.getCurrentUser()).thenReturn(customer);

        CustomMessageException ex = assertThrows(CustomMessageException.class, () ->
                chatService.openConversation(ChatConversationRequest.builder().recipientId(2L).build())
        );

        assertEquals(400, ex.getStatus());
        verify(chatConversationRepository, never()).save(any());
    }

    @Test
    void sendMessage_savesMessageUpdatesConversationAndPushesRealtime() throws Exception {
        ChatConversation conversation = conversation(50L, seller, customer, null);
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatConversationRepository.findByIdForUser(50L, 2L)).thenReturn(Optional.of(conversation));
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage message = inv.getArgument(0);
            message.setId(500L);
            message.setCreatedAt(Instant.parse("2027-01-01T10:00:00Z"));
            return message;
        });
        when(chatConversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ChatMessageResponse response = chatService.sendMessage(50L, "  Hello seller!  ", null);

        assertEquals(500L, response.getId());
        assertEquals(50L, response.getConversationId());
        assertEquals("Hello seller!", response.getContent());
        assertEquals(ChatMessageType.TEXT, response.getType());
        assertEquals(customer.getId(), response.getSender().getUserId());
        assertFalse(response.isRead());

        assertEquals("Hello seller!", conversation.getLastMessagePreview());
        assertEquals(Instant.parse("2027-01-01T10:00:00Z"), conversation.getLastMessageAt());
        verify(chatRealtimeService).sendToUser(eq("customer@example.com"), eq(response));
        verify(chatRealtimeService).sendToUser(eq("seller@example.com"), eq(response));

        ArgumentCaptor<ChatMessageSentEvent> eventCaptor = ArgumentCaptor.forClass(ChatMessageSentEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals(50L, eventCaptor.getValue().conversationId());
        assertEquals(500L, eventCaptor.getValue().messageId());
        assertEquals(2L, eventCaptor.getValue().senderId());
        assertEquals(1L, eventCaptor.getValue().recipientId());
    }

    @Test
    void sendMessage_withoutContentOrAttachment_isRejected() {
        ChatConversation conversation = conversation(50L, seller, customer, null);
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatConversationRepository.findByIdForUser(50L, 2L)).thenReturn(Optional.of(conversation));

        CustomMessageException ex = assertThrows(CustomMessageException.class, () ->
                chatService.sendMessage(50L, "   ", null)
        );

        assertEquals(400, ex.getStatus());
        verify(chatMessageRepository, never()).save(any());
    }

    @Test
    void sendMessage_withImageAttachment_uploadsAndMarksImageType() throws Exception {
        ChatConversation conversation = conversation(50L, seller, customer, null);
        MultipartFile file = new MockMultipartFile("attachment", "photo.png", "image/png", new byte[]{1, 2, 3});
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatConversationRepository.findByIdForUser(50L, 2L)).thenReturn(Optional.of(conversation));
        when(uploadValidator.validate(file, UploadCategory.CHAT_ATTACHMENT)).thenReturn(UploadFileType.PNG);
        when(storageService.upload(file, UploadCategory.CHAT_ATTACHMENT)).thenReturn("https://cdn/example/photo.png");
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage message = inv.getArgument(0);
            message.setId(501L);
            message.setCreatedAt(Instant.now());
            return message;
        });
        when(chatConversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ChatMessageResponse response = chatService.sendMessage(50L, null, file);

        assertEquals(ChatMessageType.IMAGE, response.getType());
        assertEquals("https://cdn/example/photo.png", response.getAttachmentUrl());
        assertEquals("photo.png", response.getAttachmentName());
        assertEquals("image/png", response.getAttachmentType());
        assertEquals(3L, response.getAttachmentSize());
        assertEquals("[Image]", conversation.getLastMessagePreview());
    }

    @Test
    void markConversationRead_marksOnlyMessagesNotSentByCurrentUser() {
        ChatConversation conversation = conversation(50L, seller, customer, null);
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatConversationRepository.findByIdForUser(50L, 2L)).thenReturn(Optional.of(conversation));
        when(chatMessageRepository.findUnreadMessageIds(50L, 2L)).thenReturn(List.of(11L, 12L));
        when(chatMessageRepository.markConversationRead(eq(50L), eq(2L), any(Instant.class))).thenReturn(2);

        int updated = chatService.markConversationRead(50L);

        assertEquals(2, updated);
        verify(chatMessageRepository).markConversationRead(eq(50L), eq(2L), any(Instant.class));

        ArgumentCaptor<ChatReadReceiptEvent> receiptCaptor = ArgumentCaptor.forClass(ChatReadReceiptEvent.class);
        verify(chatRealtimeService).sendReadReceipt(eq("seller@example.com"), receiptCaptor.capture());
        ChatReadReceiptEvent receipt = receiptCaptor.getValue();
        assertEquals("READ_RECEIPT", receipt.getEventType());
        assertEquals(50L, receipt.getConversationId());
        assertEquals(2L, receipt.getReaderId());
        assertEquals(List.of(11L, 12L), receipt.getMessageIds());
        assertNotNull(receipt.getReadAt());

        ArgumentCaptor<ChatUnreadSyncEvent> syncCaptor = ArgumentCaptor.forClass(ChatUnreadSyncEvent.class);
        verify(chatRealtimeService).sendUnreadSync(eq("customer@example.com"), syncCaptor.capture());
        ChatUnreadSyncEvent sync = syncCaptor.getValue();
        assertEquals("UNREAD_SYNC", sync.getEventType());
        assertEquals(50L, sync.getConversationId());
        assertEquals(0L, sync.getUnreadCount());
    }

    @Test
    void markConversationRead_broadcastsTotalUnreadSyncToAllOwnDevices() {
        ChatConversation conversation = conversation(50L, seller, customer, null);
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatConversationRepository.findByIdForUser(50L, 2L)).thenReturn(Optional.of(conversation));
        when(chatMessageRepository.findUnreadMessageIds(50L, 2L)).thenReturn(List.of(11L));
        when(chatMessageRepository.markConversationRead(eq(50L), eq(2L), any(Instant.class))).thenReturn(1);
        when(chatMessageRepository.countUnreadByUserId(2L)).thenReturn(4L);

        chatService.markConversationRead(50L);

        ArgumentCaptor<ChatUnreadSyncEvent> syncCaptor = ArgumentCaptor.forClass(ChatUnreadSyncEvent.class);
        verify(chatRealtimeService).sendUnreadSync(eq("customer@example.com"), syncCaptor.capture());
        assertEquals(4L, syncCaptor.getValue().getUnreadCount());
        assertEquals(50L, syncCaptor.getValue().getConversationId());
    }

    @Test
    void setConversationMuted_persistsAndBroadcastsToOwnDevices() {
        ChatConversation conversation = conversation(50L, seller, customer, null);
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatConversationRepository.findByIdForUser(50L, 2L)).thenReturn(Optional.of(conversation));
        when(chatConversationMuteRepository.findByConversationIdAndUserId(50L, 2L))
                .thenReturn(Optional.empty());
        when(chatConversationMuteRepository.existsByConversationIdAndUserId(50L, 2L)).thenReturn(true);

        ChatConversationResponse response = chatService.setConversationMuted(50L, true);

        assertTrue(response.isMuted());
        ArgumentCaptor<ChatConversationMute> muteCaptor = ArgumentCaptor.forClass(ChatConversationMute.class);
        verify(chatConversationMuteRepository).save(muteCaptor.capture());
        assertEquals(50L, muteCaptor.getValue().getConversation().getId());
        assertEquals(2L, muteCaptor.getValue().getUser().getId());
        ArgumentCaptor<ChatConversationMuteEvent> eventCaptor =
                ArgumentCaptor.forClass(ChatConversationMuteEvent.class);
        verify(chatRealtimeService).sendMuteUpdate(eq("customer@example.com"), eventCaptor.capture());
        assertEquals("CONVERSATION_MUTED", eventCaptor.getValue().getEventType());
        assertTrue(eventCaptor.getValue().isMuted());
    }

    @Test
    void setConversationMutedFalse_deletesMuteRowAndReturnsUnmuted() {
        ChatConversation conversation = conversation(50L, seller, customer, null);
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatConversationRepository.findByIdForUser(50L, 2L)).thenReturn(Optional.of(conversation));
        when(chatConversationMuteRepository.existsByConversationIdAndUserId(50L, 2L)).thenReturn(false);

        ChatConversationResponse response = chatService.setConversationMuted(50L, false);

        assertFalse(response.isMuted());
        verify(chatConversationMuteRepository).deleteByConversationIdAndUserId(50L, 2L);
        verify(chatConversationMuteRepository, never()).save(any());
        verify(chatRealtimeService).sendMuteUpdate(eq("customer@example.com"), any());
    }

    @Test
    void setActiveConversation_requiresParticipantAndTracksActiveState() {
        ChatConversation conversation = conversation(50L, seller, customer, null);
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatConversationRepository.findByIdForUser(50L, 2L)).thenReturn(Optional.of(conversation));

        chatService.setActiveConversation(50L);

        verify(activeConversationService).setActiveConversation(2L, 50L);

        chatService.clearActiveConversation(50L);
        verify(activeConversationService).clearActiveConversation(2L, 50L);
    }

    @Test
    void setActiveConversation_forNonParticipant_isNotFound() {
        when(authService.getCurrentUser()).thenReturn(thirdUser);
        when(chatConversationRepository.findByIdForUser(50L, 3L)).thenReturn(Optional.empty());

        CustomMessageException ex = assertThrows(CustomMessageException.class, () ->
                chatService.setActiveConversation(50L)
        );

        assertEquals(404, ex.getStatus());
        verifyNoInteractions(activeConversationService);
    }

    @Test
    void markConversationRead_withNoUnreadMessages_doesNotSendReceipt() {
        ChatConversation conversation = conversation(50L, seller, customer, null);
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatConversationRepository.findByIdForUser(50L, 2L)).thenReturn(Optional.of(conversation));
        when(chatMessageRepository.findUnreadMessageIds(50L, 2L)).thenReturn(List.of());
        when(chatMessageRepository.markConversationRead(eq(50L), eq(2L), any(Instant.class))).thenReturn(0);

        int updated = chatService.markConversationRead(50L);

        assertEquals(0, updated);
        verify(chatRealtimeService, never()).sendReadReceipt(any(), any());
    }

    @Test
    void openConversation_includesOtherParticipantPresence() {
        ChatConversation existing = ChatConversation.builder()
                .id(77L)
                .type(ChatConversationType.DIRECT)
                .conversationKey("u1-2-direct")
                .participantOne(seller)
                .participantTwo(customer)
                .lastMessageAt(Instant.now())
                .createdAt(Instant.now())
                .build();
        Instant lastSeen = Instant.parse("2027-01-01T09:00:00Z");
        when(authService.getCurrentUser()).thenReturn(customer);
        when(userRepository.findById(1L)).thenReturn(Optional.of(seller));
        when(chatConversationRepository.findByConversationKey("u1-2-direct")).thenReturn(Optional.of(existing));
        when(chatMessageRepository.countByConversationIdAndSenderIdNotAndReadAtIsNull(77L, 2L)).thenReturn(0L);
        when(userPresenceService.isOnline(1L)).thenReturn(true);
        when(userPresenceService.getLastSeenAt(1L)).thenReturn(lastSeen);

        ChatConversationResponse response = chatService.openConversation(
                ChatConversationRequest.builder().recipientId(1L).build()
        );

        assertTrue(response.isOtherParticipantOnline());
        assertEquals(lastSeen, response.getOtherParticipantLastSeenAt());
    }

    @Test
    void getConversation_forNonParticipant_isNotFound() {
        when(authService.getCurrentUser()).thenReturn(thirdUser);
        when(chatConversationRepository.findByIdForUser(50L, 3L)).thenReturn(Optional.empty());

        CustomMessageException ex = assertThrows(CustomMessageException.class, () ->
                chatService.getConversation(50L)
        );

        assertEquals(404, ex.getStatus());
    }

    @Test
    void getMyUnreadCount_returnsRepositoryCount() {
        when(authService.getCurrentUser()).thenReturn(customer);
        when(chatMessageRepository.countUnreadByUserId(2L)).thenReturn(7L);

        assertEquals(7L, chatService.getMyUnreadCount());
    }

    private ChatConversation conversation(Long id, User one, User two, MarketplaceListing listing) {
        return ChatConversation.builder()
                .id(id)
                .conversationKey("u1-2-direct")
                .type(listing != null ? ChatConversationType.MARKETPLACE : ChatConversationType.DIRECT)
                .participantOne(one)
                .participantTwo(two)
                .listing(listing)
                .lastMessageAt(Instant.now())
                .createdAt(Instant.now())
                .build();
    }

    private User user(Long id, String username, String nickname, String email) {
        User user = User.builder()
                .username(username)
                .nickname(nickname)
                .email(email)
                .password("secret")
                .profile("https://cdn/avatar.png")
                .roles(List.of())
                .verified(true)
                .build();
        user.setId(id);
        return user;
    }
}
