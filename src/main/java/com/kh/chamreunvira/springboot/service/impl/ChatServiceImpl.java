package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.AuthorResponse;
import com.kh.chamreunvira.springboot.dto.ChatConversationRequest;
import com.kh.chamreunvira.springboot.dto.ChatConversationResponse;
import com.kh.chamreunvira.springboot.dto.ChatListingResponse;
import com.kh.chamreunvira.springboot.dto.ChatMessageResponse;
import com.kh.chamreunvira.springboot.dto.ChatReadReceiptEvent;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.enumz.ChatConversationType;
import com.kh.chamreunvira.springboot.enumz.ChatMessageType;
import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import com.kh.chamreunvira.springboot.enumz.UploadFileType;
import com.kh.chamreunvira.springboot.event.ChatMessageSentEvent;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.ChatConversation;
import com.kh.chamreunvira.springboot.model.ChatMessage;
import com.kh.chamreunvira.springboot.model.MarketplaceListing;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.ChatConversationRepository;
import com.kh.chamreunvira.springboot.repository.ChatMessageRepository;
import com.kh.chamreunvira.springboot.repository.MarketplaceListingRepository;
import com.kh.chamreunvira.springboot.repository.UserRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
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
import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private static final int MAX_MESSAGE_LENGTH = 4000;
    private static final int MAX_PREVIEW_LENGTH = 255;

    private final ChatConversationRepository chatConversationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final MarketplaceListingRepository marketplaceListingRepository;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final StorageService storageService;
    private final UploadValidator uploadValidator;
    private final ChatRealtimeService chatRealtimeService;
    private final UserPresenceService userPresenceService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public ChatConversationResponse openConversation(ChatConversationRequest request) {
        User currentUser = authService.getCurrentUser();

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
        chatConversationRepository.deleteById(conversation.getId());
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
            User otherParticipant = conversation.getOtherParticipant(currentUser.getId());
            if (otherParticipant != null) {
                chatRealtimeService.sendReadReceipt(
                        otherParticipant.getEmail(),
                        ChatReadReceiptEvent.builder()
                                .eventType("READ_RECEIPT")
                                .conversationId(conversation.getId())
                                .readerId(currentUser.getId())
                                .readAt(readAt)
                                .messageIds(unreadMessageIds)
                                .build()
                );
            }
        }
        return updated;
    }

    @Override
    @Transactional(readOnly = true)
    public long getMyUnreadCount() {
        User currentUser = authService.getCurrentUser();
        return chatMessageRepository.countUnreadByUserId(currentUser.getId());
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

        Long otherParticipantId = otherParticipant != null ? otherParticipant.getId() : null;
        return ChatConversationResponse.builder()
                .id(conversation.getId())
                .type(conversation.getType())
                .otherParticipant(otherParticipant != null ? toAuthorResponse(otherParticipant) : null)
                .otherParticipantOnline(userPresenceService.isOnline(otherParticipantId))
                .otherParticipantLastSeenAt(userPresenceService.getLastSeenAt(otherParticipantId))
                .listing(toListingResponse(conversation.getListing()))
                .lastMessagePreview(conversation.getLastMessagePreview())
                .lastMessageAt(conversation.getLastMessageAt())
                .unreadCount(unreadCount)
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
