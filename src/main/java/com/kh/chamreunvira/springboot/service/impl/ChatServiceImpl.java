package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.AuthorResponse;
import com.kh.chamreunvira.springboot.dto.ChatConversationMuteEvent;
import com.kh.chamreunvira.springboot.dto.ChatConversationRequest;
import com.kh.chamreunvira.springboot.dto.ChatConversationResponse;
import com.kh.chamreunvira.springboot.dto.ChatListingResponse;
import com.kh.chamreunvira.springboot.dto.ChatMessageResponse;
import com.kh.chamreunvira.springboot.dto.ChatReadReceiptEvent;
import com.kh.chamreunvira.springboot.dto.ChatUnreadSyncEvent;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.enumz.ChatConversationType;
import com.kh.chamreunvira.springboot.enumz.ChatMessageType;
import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import com.kh.chamreunvira.springboot.enumz.UploadFileType;
import com.kh.chamreunvira.springboot.event.ChatMessageSentEvent;
import com.kh.chamreunvira.springboot.event.GroupChatMessageSentEvent;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.ChatConversation;
import com.kh.chamreunvira.springboot.model.ChatConversationMute;
import com.kh.chamreunvira.springboot.model.ChatConversationParticipant;
import com.kh.chamreunvira.springboot.model.ChatMessage;
import com.kh.chamreunvira.springboot.model.MarketplaceListing;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.ChatConversationMuteRepository;
import com.kh.chamreunvira.springboot.repository.ChatConversationParticipantRepository;
import com.kh.chamreunvira.springboot.repository.ChatConversationRepository;
import com.kh.chamreunvira.springboot.repository.ChatMessageRepository;
import com.kh.chamreunvira.springboot.repository.MarketplaceListingRepository;
import com.kh.chamreunvira.springboot.repository.UserRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.ActiveConversationService;
import com.kh.chamreunvira.springboot.service.ChatRealtimeService;
import com.kh.chamreunvira.springboot.service.ChatService;
import com.kh.chamreunvira.springboot.service.StorageService;
import com.kh.chamreunvira.springboot.service.UserPresenceService;
import com.kh.chamreunvira.springboot.utils.UploadValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private static final int MAX_MESSAGE_LENGTH = 4000;
    private static final int MAX_PREVIEW_LENGTH = 255;

    private final ChatConversationRepository chatConversationRepository;
    private final ChatConversationParticipantRepository chatConversationParticipantRepository;
    private final ChatConversationMuteRepository chatConversationMuteRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final MarketplaceListingRepository marketplaceListingRepository;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final StorageService storageService;
    private final UploadValidator uploadValidator;
    private final ChatRealtimeService chatRealtimeService;
    private final UserPresenceService userPresenceService;
    private final ActiveConversationService activeConversationService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public ChatConversationResponse openConversation(ChatConversationRequest request) {
        User currentUser = authService.getCurrentUser();

        if (request.getParticipantIds() != null && !request.getParticipantIds().isEmpty()) {
            return openGroupConversation(currentUser, request);
        }

        MarketplaceListing listing = null;
        if (request.getListingId() != null) {
            listing = marketplaceListingRepository.findById(request.getListingId())
                    .orElseThrow(() -> new CustomMessageException("Listing not found.", HttpStatus.NOT_FOUND.value()));
        }

        User recipient = resolveRecipient(currentUser, listing, request.getRecipientId());

        User participantOne = currentUser.getId() < recipient.getId() ? currentUser : recipient;
        User participantTwo = currentUser.getId() < recipient.getId() ? recipient : currentUser;

        String conversationKey = buildConversationKey(
                participantOne.getId(),
                participantTwo.getId(),
                listing != null ? listing.getId() : null
        );

        var existing = chatConversationRepository.findByConversationKey(conversationKey);
        if (existing.isPresent()) {
            return toConversationResponse(existing.get(), currentUser);
        }

        ChatConversation conversation = ChatConversation.builder()
                .conversationKey(conversationKey)
                .type(listing != null ? ChatConversationType.MARKETPLACE : ChatConversationType.DIRECT)
                .participantOne(participantOne)
                .participantTwo(participantTwo)
                .listing(listing)
                .build();

        ChatConversation saved = chatConversationRepository.save(conversation);
        return toConversationResponse(saved, currentUser);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ChatConversationResponse> getMyConversations(int page, int size) {
        User currentUser = authService.getCurrentUser();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));

        Page<ChatConversation> result = chatConversationRepository.findByUserId(
                currentUser.getId(),
                PageRequest.of(safePage, safeSize, Sort.by(
                        Sort.Direction.DESC,
                        "lastMessageAt",
                        "id"
                ))
        );

        return toConversationPageResponse(result, currentUser);
    }

    @Override
    @Transactional(readOnly = true)
    public ChatConversationResponse getConversation(Long conversationId) {
        User currentUser = authService.getCurrentUser();
        ChatConversation conversation = getConversationForUser(conversationId, currentUser.getId());
        return toConversationResponse(conversation, currentUser);
    }

    @Override
    @Transactional
    public void deleteConversation(Long conversationId) {
        User currentUser = authService.getCurrentUser();
        ChatConversation conversation = getConversationForUser(conversationId, currentUser.getId());
        chatMessageRepository.deleteByConversationId(conversation.getId());
        chatConversationParticipantRepository.deleteByConversationId(conversation.getId());
        chatConversationMuteRepository.deleteByConversationId(conversation.getId());
        chatConversationRepository.deleteById(conversation.getId());
        activeConversationService.clearActiveConversation(currentUser.getId(), conversation.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ChatMessageResponse> getMessages(Long conversationId, int page, int size) {
        User currentUser = authService.getCurrentUser();
        ChatConversation conversation = getConversationForUser(conversationId, currentUser.getId());
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));

        Page<ChatMessage> result = chatMessageRepository.findByConversationIdOrderByCreatedAtDescIdDesc(
                conversation.getId(),
                PageRequest.of(safePage, safeSize)
        );

        return PageResponse.<ChatMessageResponse>builder()
                .content(result.getContent().stream().map(this::toMessageResponse).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .hasNext(result.hasNext())
                .hasPrevious(result.hasPrevious())
                .last(result.isLast())
                .build();
    }

    @Override
    @Transactional
    public ChatMessageResponse sendMessage(Long conversationId, String content, MultipartFile attachment) throws Exception {
        User currentUser = authService.getCurrentUser();
        ChatConversation conversation = getConversationForUser(conversationId, currentUser.getId());

        String normalizedContent = trimToNull(content);
        if (normalizedContent != null && normalizedContent.length() > MAX_MESSAGE_LENGTH) {
            throw new CustomMessageException(
                    "Message must be " + MAX_MESSAGE_LENGTH + " characters or fewer.",
                    HttpStatus.BAD_REQUEST.value()
            );
        }

        MultipartFile validAttachment = attachment != null && !attachment.isEmpty() ? attachment : null;
        if (normalizedContent == null && validAttachment == null) {
            throw new CustomMessageException(
                    "Message content or an attachment is required.",
                    HttpStatus.BAD_REQUEST.value()
            );
        }

        ChatMessageType messageType = ChatMessageType.TEXT;
        String attachmentUrl = null;
        String attachmentName = null;
        String attachmentType = null;
        Long attachmentSize = null;

        if (validAttachment != null) {
            UploadFileType fileType = uploadValidator.validate(validAttachment, UploadCategory.CHAT_ATTACHMENT);
            attachmentUrl = storageService.upload(validAttachment, UploadCategory.CHAT_ATTACHMENT);
            attachmentName = truncate(validAttachment.getOriginalFilename(), 255);
            attachmentType = truncate(validAttachment.getContentType(), 100);
            attachmentSize = validAttachment.getSize();
            messageType = resolveMessageType(fileType);
        }

        ChatMessage message = ChatMessage.builder()
                .conversation(conversation)
                .sender(currentUser)
                .content(normalizedContent)
                .type(messageType)
                .attachmentUrl(attachmentUrl)
                .attachmentName(attachmentName)
                .attachmentType(attachmentType)
                .attachmentSize(attachmentSize)
                .build();

        ChatMessage saved = chatMessageRepository.save(message);
        Instant messageTime = saved.getCreatedAt() != null ? saved.getCreatedAt() : Instant.now();

        conversation.setLastMessageAt(messageTime);
        conversation.setLastMessagePreview(buildPreview(normalizedContent, messageType));
        chatConversationRepository.save(conversation);

        ChatMessageResponse response = toMessageResponse(saved);
        if (conversation.getType() == ChatConversationType.GROUP) {
            chatRealtimeService.sendToUser(currentUser.getEmail(), response);
            List<Long> recipientIds = new ArrayList<>();
            List<ChatConversationParticipant> others = chatConversationParticipantRepository
                    .findByConversationIdAndUserIdNot(conversation.getId(), currentUser.getId());
            if (others != null) {
                for (ChatConversationParticipant participant : others) {
                    User participantUser = participant.getUser();
                    if (participantUser == null || participantUser.getId().equals(currentUser.getId())) {
                        continue;
                    }
                    recipientIds.add(participantUser.getId());
                    chatRealtimeService.sendToUser(participantUser.getEmail(), response);
                }
            }
            if (!recipientIds.isEmpty()) {
                eventPublisher.publishEvent(new GroupChatMessageSentEvent(
                        conversation.getId(),
                        saved.getId(),
                        currentUser.getId(),
                        recipientIds
                ));
            }
        } else {
            User otherParticipant = conversation.getOtherParticipant(currentUser.getId());
            if (otherParticipant != null) {
                chatRealtimeService.sendToUser(currentUser.getEmail(), response);
                chatRealtimeService.sendToUser(otherParticipant.getEmail(), response);
                eventPublisher.publishEvent(new ChatMessageSentEvent(
                        conversation.getId(),
                        saved.getId(),
                        currentUser.getId(),
                        otherParticipant.getId()
                ));
            }
        }

        return response;
    }

    @Override
    @Transactional
    public int markConversationRead(Long conversationId) {
        User currentUser = authService.getCurrentUser();
        ChatConversation conversation = getConversationForUser(conversationId, currentUser.getId());
        Instant readAt = Instant.now();
        List<Long> unreadMessageIds = chatMessageRepository.findUnreadMessageIds(
                conversation.getId(),
                currentUser.getId()
        );
        int updated = chatMessageRepository.markConversationRead(
                conversation.getId(),
                currentUser.getId(),
                readAt
        );
        if (updated > 0) {
            ChatReadReceiptEvent receipt = ChatReadReceiptEvent.builder()
                    .eventType("READ_RECEIPT")
                    .conversationId(conversation.getId())
                    .readerId(currentUser.getId())
                    .readAt(readAt)
                    .messageIds(unreadMessageIds)
                    .build();
            if (conversation.getType() == ChatConversationType.GROUP) {
                List<ChatConversationParticipant> others = chatConversationParticipantRepository
                        .findByConversationIdAndUserIdNot(conversation.getId(), currentUser.getId());
                if (others != null) {
                    for (ChatConversationParticipant participant : others) {
                        User participantUser = participant.getUser();
                        if (participantUser != null && !participantUser.getId().equals(currentUser.getId())) {
                            chatRealtimeService.sendReadReceipt(participantUser.getEmail(), receipt);
                        }
                    }
                }
            } else {
                User otherParticipant = conversation.getOtherParticipant(currentUser.getId());
                if (otherParticipant != null) {
                    chatRealtimeService.sendReadReceipt(otherParticipant.getEmail(), receipt);
                }
            }

            long totalUnread = chatMessageRepository.countUnreadByUserId(currentUser.getId());
            chatRealtimeService.sendUnreadSync(
                    currentUser.getEmail(),
                    ChatUnreadSyncEvent.builder()
                            .eventType("UNREAD_SYNC")
                            .conversationId(conversation.getId())
                            .unreadCount(totalUnread)
                            .build()
            );
        }
        return updated;
    }

    @Override
    @Transactional
    public ChatConversationResponse setConversationMuted(Long conversationId, boolean muted) {
        User currentUser = authService.getCurrentUser();
        ChatConversation conversation = getConversationForUser(conversationId, currentUser.getId());
        if (muted) {
            ChatConversationMute mute = chatConversationMuteRepository
                    .findByConversationIdAndUserId(conversation.getId(), currentUser.getId())
                    .orElseGet(() -> ChatConversationMute.builder()
                            .conversation(conversation)
                            .user(currentUser)
                            .build());
            mute.setMutedAt(Instant.now());
            chatConversationMuteRepository.save(mute);
        } else {
            chatConversationMuteRepository.deleteByConversationIdAndUserId(
                    conversation.getId(),
                    currentUser.getId()
            );
        }
        chatRealtimeService.sendMuteUpdate(
                currentUser.getEmail(),
                ChatConversationMuteEvent.builder()
                        .eventType("CONVERSATION_MUTED")
                        .conversationId(conversation.getId())
                        .muted(muted)
                        .build()
        );
        return toConversationResponse(conversation, currentUser);
    }

    @Override
    @Transactional(readOnly = true)
    public void setActiveConversation(Long conversationId) {
        User currentUser = authService.getCurrentUser();
        ChatConversation conversation = getConversationForUser(conversationId, currentUser.getId());
        activeConversationService.setActiveConversation(currentUser.getId(), conversation.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public void clearActiveConversation(Long conversationId) {
        User currentUser = authService.getCurrentUser();
        activeConversationService.clearActiveConversation(currentUser.getId(), conversationId);
    }

    @Override
    @Transactional(readOnly = true)
    public long getMyUnreadCount() {
        User currentUser = authService.getCurrentUser();
        return chatMessageRepository.countUnreadByUserId(currentUser.getId());
    }

    private ChatConversationResponse openGroupConversation(User currentUser, ChatConversationRequest request) {
        if (request.getListingId() != null) {
            throw new CustomMessageException(
                    "Group conversations cannot be linked to a marketplace listing.",
                    HttpStatus.BAD_REQUEST.value()
            );
        }
        Set<Long> requestedIds = new LinkedHashSet<>(request.getParticipantIds());
        requestedIds.remove(currentUser.getId());
        requestedIds.remove(null);
        if (requestedIds.isEmpty()) {
            throw new CustomMessageException(
                    "A group conversation needs at least one other participant.",
                    HttpStatus.BAD_REQUEST.value()
            );
        }

        List<User> others = new ArrayList<>();
        for (Long participantId : requestedIds) {
            User participant = userRepository.findById(participantId)
                    .orElseThrow(() -> new CustomMessageException("User not found.", HttpStatus.NOT_FOUND.value()));
            if (!participant.getId().equals(currentUser.getId())) {
                others.add(participant);
            }
        }
        if (others.isEmpty()) {
            throw new CustomMessageException(
                    "A group conversation needs at least one other participant.",
                    HttpStatus.BAD_REQUEST.value()
            );
        }

        ChatConversation conversation = ChatConversation.builder()
                .conversationKey("group-" + UUID.randomUUID())
                .type(ChatConversationType.GROUP)
                .participantOne(currentUser)
                .participantTwo(others.getFirst())
                .name(resolveGroupName(request.getName(), currentUser, others))
                .build();

        ChatConversation saved = chatConversationRepository.save(conversation);
        List<ChatConversationParticipant> participants = new ArrayList<>();
        participants.add(ChatConversationParticipant.builder()
                .conversation(saved)
                .user(currentUser)
                .build());
        for (User other : others) {
            participants.add(ChatConversationParticipant.builder()
                    .conversation(saved)
                    .user(other)
                    .build());
        }
        chatConversationParticipantRepository.saveAll(participants);
        saved.setParticipants(participants);
        return toConversationResponse(saved, currentUser);
    }

    private String resolveGroupName(String requestedName, User currentUser, List<User> others) {
        if (requestedName != null && !requestedName.trim().isEmpty()) {
            return truncate(requestedName.trim(), 120);
        }
        StringBuilder builder = new StringBuilder(displayName(currentUser));
        for (User other : others) {
            builder.append(", ").append(displayName(other));
        }
        return truncate(builder.toString(), 120);
    }

    private String displayName(User user) {
        if (user == null) {
            return "User";
        }
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname().trim();
        }
        return user.getFullName() == null ? "User" : user.getFullName();
    }

    private User resolveRecipient(User currentUser, MarketplaceListing listing, Long recipientId) {
        if (listing == null) {
            if (recipientId == null) {
                throw new CustomMessageException(
                        "recipientId is required to start a conversation.",
                        HttpStatus.BAD_REQUEST.value()
                );
            }
            return requireOtherUser(currentUser, recipientId);
        }

        User seller = listing.getSeller();
        if (recipientId == null) {
            if (seller.getId().equals(currentUser.getId())) {
                throw new CustomMessageException(
                        "recipientId is required when starting a conversation on your own listing.",
                        HttpStatus.BAD_REQUEST.value()
                );
            }
            return seller;
        }

        User recipient = requireOtherUser(currentUser, recipientId);
        boolean currentIsSeller = seller.getId().equals(currentUser.getId());
        if (!currentIsSeller && !recipient.getId().equals(seller.getId())) {
            throw new CustomMessageException(
                    "A listing conversation must be with the listing seller.",
                    HttpStatus.BAD_REQUEST.value()
            );
        }
        return recipient;
    }

    private User requireOtherUser(User currentUser, Long recipientId) {
        if (recipientId.equals(currentUser.getId())) {
            throw new CustomMessageException(
                    "You cannot start a conversation with yourself.",
                    HttpStatus.BAD_REQUEST.value()
            );
        }
        return userRepository.findById(recipientId)
                .orElseThrow(() -> new CustomMessageException("User not found.", HttpStatus.NOT_FOUND.value()));
    }

    private ChatConversation getConversationForUser(Long conversationId, Long userId) {
        return chatConversationRepository.findByIdForUser(conversationId, userId)
                .orElseThrow(() -> new CustomMessageException("Conversation not found.", HttpStatus.NOT_FOUND.value()));
    }

    private String buildConversationKey(Long participantOneId, Long participantTwoId, Long listingId) {
        return "u" + participantOneId + "-" + participantTwoId
                + (listingId != null ? "-l" + listingId : "-direct");
    }

    private ChatMessageType resolveMessageType(UploadFileType fileType) {
        if (fileType.isImage()) {
            return ChatMessageType.IMAGE;
        }
        if (fileType.isAudio()) {
            return ChatMessageType.AUDIO;
        }
        if (fileType.isVideo()) {
            return ChatMessageType.VIDEO;
        }
        return ChatMessageType.FILE;
    }

    private String buildPreview(String content, ChatMessageType messageType) {
        if (content != null) {
            return truncate(content, MAX_PREVIEW_LENGTH);
        }
        return switch (messageType) {
            case IMAGE -> "[Image]";
            case AUDIO -> "[Audio]";
            case VIDEO -> "[Video]";
            case FILE -> "[File]";
            default -> "";
        };
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private PageResponse<ChatConversationResponse> toConversationPageResponse(
            Page<ChatConversation> result,
            User currentUser
    ) {
        return PageResponse.<ChatConversationResponse>builder()
                .content(result.getContent().stream()
                        .map(conversation -> toConversationResponse(conversation, currentUser))
                        .toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .hasNext(result.hasNext())
                .hasPrevious(result.hasPrevious())
                .last(result.isLast())
                .build();
    }

    private ChatConversationResponse toConversationResponse(ChatConversation conversation, User currentUser) {
        User otherParticipant = conversation.getOtherParticipant(currentUser.getId());
        long unreadCount = chatMessageRepository.countByConversationIdAndSenderIdNotAndReadAtIsNull(
                conversation.getId(),
                currentUser.getId()
        );

        List<AuthorResponse> participantResponses = null;
        if (conversation.getType() == ChatConversationType.GROUP) {
            participantResponses = new ArrayList<>();
            List<ChatConversationParticipant> stored = conversation.getParticipants();
            if (stored == null || stored.isEmpty()) {
                stored = chatConversationParticipantRepository.findByConversationId(conversation.getId());
            }
            if (stored != null) {
                for (ChatConversationParticipant participant : stored) {
                    if (participant.getUser() != null) {
                        participantResponses.add(toAuthorResponse(participant.getUser()));
                    }
                }
            }
        }

        Long otherParticipantId = otherParticipant != null ? otherParticipant.getId() : null;
        return ChatConversationResponse.builder()
                .id(conversation.getId())
                .type(conversation.getType())
                .name(conversation.getName())
                .participants(participantResponses)
                .otherParticipant(otherParticipant != null ? toAuthorResponse(otherParticipant) : null)
                .otherParticipantOnline(userPresenceService.isOnline(otherParticipantId))
                .otherParticipantLastSeenAt(userPresenceService.getLastSeenAt(otherParticipantId))
                .listing(toListingResponse(conversation.getListing()))
                .lastMessagePreview(conversation.getLastMessagePreview())
                .lastMessageAt(conversation.getLastMessageAt())
                .unreadCount(unreadCount)
                .muted(chatConversationMuteRepository.existsByConversationIdAndUserId(
                        conversation.getId(),
                        currentUser.getId()
                ))
                .createdAt(conversation.getCreatedAt())
                .updatedAt(conversation.getUpdatedAt())
                .build();
    }

    private ChatListingResponse toListingResponse(MarketplaceListing listing) {
        if (listing == null) {
            return null;
        }
        String image = null;
        if (listing.getImages() != null && !listing.getImages().isEmpty()) {
            image = listing.getImages().getFirst();
        }
        return ChatListingResponse.builder()
                .id(listing.getId())
                .title(listing.getTitle())
                .price(listing.getPrice())
                .currency(listing.getCurrency())
                .status(listing.getStatus())
                .image(image)
                .build();
    }

    private ChatMessageResponse toMessageResponse(ChatMessage message) {
        return ChatMessageResponse.builder()
                .id(message.getId())
                .conversationId(message.getConversation() != null ? message.getConversation().getId() : null)
                .sender(toAuthorResponse(message.getSender()))
                .content(message.getContent())
                .type(message.getType())
                .attachmentUrl(message.getAttachmentUrl())
                .attachmentName(message.getAttachmentName())
                .attachmentType(message.getAttachmentType())
                .attachmentSize(message.getAttachmentSize())
                .read(message.isRead())
                .readAt(message.getReadAt())
                .createdAt(message.getCreatedAt())
                .build();
    }

    private AuthorResponse toAuthorResponse(User user) {
        return new AuthorResponse(
                user.getId(),
                user.getFullName(),
                user.getNickname(),
                user.getProfile(),
                user.isVerified()
        );
    }
}
