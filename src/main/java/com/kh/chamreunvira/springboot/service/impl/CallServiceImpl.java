package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.config.LiveKitProperties;
import com.kh.chamreunvira.springboot.dto.AuthorResponse;
import com.kh.chamreunvira.springboot.dto.CallDirectRequest;
import com.kh.chamreunvira.springboot.dto.CallGroupRequest;
import com.kh.chamreunvira.springboot.dto.CallHistoryResponse;
import com.kh.chamreunvira.springboot.dto.CallIncomingResponse;
import com.kh.chamreunvira.springboot.dto.CallInvitationResponse;
import com.kh.chamreunvira.springboot.dto.CallInviteRequest;
import com.kh.chamreunvira.springboot.dto.CallParticipantResponse;
import com.kh.chamreunvira.springboot.dto.CallRealtimeEvent;
import com.kh.chamreunvira.springboot.dto.CallResponse;
import com.kh.chamreunvira.springboot.dto.CallTokenResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.enumz.CallHistoryOutcome;
import com.kh.chamreunvira.springboot.enumz.CallInvitationStatus;
import com.kh.chamreunvira.springboot.enumz.CallMediaType;
import com.kh.chamreunvira.springboot.enumz.CallParticipantRole;
import com.kh.chamreunvira.springboot.enumz.CallParticipantStatus;
import com.kh.chamreunvira.springboot.enumz.CallRoomStatus;
import com.kh.chamreunvira.springboot.enumz.CallRoomType;
import com.kh.chamreunvira.springboot.enumz.FriendRequestStatus;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.CallHistory;
import com.kh.chamreunvira.springboot.model.CallInvitation;
import com.kh.chamreunvira.springboot.model.CallParticipant;
import com.kh.chamreunvira.springboot.model.CallRoom;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.CallHistoryRepository;
import com.kh.chamreunvira.springboot.repository.CallInvitationRepository;
import com.kh.chamreunvira.springboot.repository.CallParticipantRepository;
import com.kh.chamreunvira.springboot.repository.CallRoomRepository;
import com.kh.chamreunvira.springboot.repository.FriendRequestRepository;
import com.kh.chamreunvira.springboot.repository.UserRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.CallRealtimeService;
import com.kh.chamreunvira.springboot.service.CallService;
import com.kh.chamreunvira.springboot.service.LiveKitService;
import livekit.LivekitWebhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CallServiceImpl implements CallService {

    private static final int MAX_TITLE_LENGTH = 120;
    private static final List<CallParticipantStatus> ACTIVE_PARTICIPANT_STATUSES = List.of(
            CallParticipantStatus.INVITED,
            CallParticipantStatus.ACCEPTED,
            CallParticipantStatus.JOINED
    );

    private final CallRoomRepository callRoomRepository;
    private final CallParticipantRepository callParticipantRepository;
    private final CallInvitationRepository callInvitationRepository;
    private final CallHistoryRepository callHistoryRepository;
    private final UserRepository userRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final AuthService authService;
    private final LiveKitService liveKitService;
    private final CallRealtimeService callRealtimeService;
    private final LiveKitProperties liveKitProperties;

    @Override
    @Transactional
    public CallResponse startDirectCall(CallDirectRequest request) {
        liveKitService.requireConfigured();
        User host = authService.getCurrentUser();
        if (request == null || request.getInviteeId() == null) {
            throw badRequest("Invitee is required.");
        }
        if (host.getId().equals(request.getInviteeId())) {
            throw badRequest("You cannot call yourself.");
        }
        User invitee = userRepository.findById(request.getInviteeId())
                .orElseThrow(() -> notFound("User not found."));
        assertFriends(host, invitee, "You can only call friends.");

        CallMediaType callType = request.getCallType() == null ? CallMediaType.VIDEO : request.getCallType();
        Instant now = Instant.now();
        CallRoom room = CallRoom.builder()
                .roomName(generateRoomName())
                .type(CallRoomType.DIRECT)
                .callType(callType)
                .title(null)
                .status(CallRoomStatus.ACTIVE)
                .host(host)
                .maxParticipants(2)
                .build();
        room = callRoomRepository.save(room);

        CallParticipant hostParticipant = saveParticipant(room, host, CallParticipantRole.HOST, CallParticipantStatus.JOINED, now);
        CallParticipant inviteeParticipant = saveParticipant(room, invitee, CallParticipantRole.PARTICIPANT, CallParticipantStatus.INVITED, now);

        CallInvitation invitation = callInvitationRepository.save(CallInvitation.builder()
                .callRoom(room)
                .inviter(host)
                .invitee(invitee)
                .status(CallInvitationStatus.PENDING)
                .expiresAt(now.plusSeconds(invitationTtlSeconds()))
                .build());

        List<CallParticipant> participants = List.of(hostParticipant, inviteeParticipant);
        broadcastInvitation(room, invitation, participants);

        return toResponse(room, host, hostParticipant, participants);
    }

    @Override
    @Transactional
    public CallResponse createGroupCall(CallGroupRequest request) {
        liveKitService.requireConfigured();
        User host = authService.getCurrentUser();
        if (request == null || request.getTitle() == null || request.getTitle().trim().isEmpty()) {
            throw badRequest("Call title is required.");
        }
        String title = request.getTitle().trim();
        if (title.length() > MAX_TITLE_LENGTH) {
            throw badRequest("Call title must be " + MAX_TITLE_LENGTH + " characters or fewer.");
        }

        Set<Long> inviteeIds = normalizeUserIds(request.getParticipantIds(), host.getId());
        if (inviteeIds.isEmpty()) {
            throw badRequest("At least one other participant is required.");
        }
        int maxParticipants = maxGroupParticipants();
        if (inviteeIds.size() + 1 > maxParticipants) {
            throw badRequest("Group calls support at most " + maxParticipants + " participants.");
        }

        List<User> invitees = resolveInvitees(host, inviteeIds);
        CallMediaType callType = request.getCallType() == null ? CallMediaType.VIDEO : request.getCallType();
        Instant now = Instant.now();

        CallRoom room = callRoomRepository.save(CallRoom.builder()
                .roomName(generateRoomName())
                .type(CallRoomType.GROUP)
                .callType(callType)
                .title(title)
                .status(CallRoomStatus.ACTIVE)
                .host(host)
                .maxParticipants(maxParticipants)
                .build());

        CallParticipant hostParticipant = saveParticipant(room, host, CallParticipantRole.HOST, CallParticipantStatus.JOINED, now);
        List<CallParticipant> participants = new ArrayList<>();
        participants.add(hostParticipant);
        List<CallInvitation> invitations = new ArrayList<>();

        for (User invitee : invitees) {
            CallParticipant participant = saveParticipant(
                    room, invitee, CallParticipantRole.PARTICIPANT, CallParticipantStatus.INVITED, now
            );
            participants.add(participant);
            invitations.add(callInvitationRepository.save(CallInvitation.builder()
                    .callRoom(room)
                    .inviter(host)
                    .invitee(invitee)
                    .status(CallInvitationStatus.PENDING)
                    .expiresAt(now.plusSeconds(invitationTtlSeconds()))
                    .build()));
        }
        for (CallInvitation invitation : invitations) {
            broadcastInvitation(room, invitation, participants);
        }

        return toResponse(room, host, hostParticipant, participants);
    }

    @Override
    @Transactional(readOnly = true)
    public CallResponse getCall(Long callId) {
        User current = authService.getCurrentUser();
        CallRoom room = findRoom(callId);
        CallParticipant participant = callParticipantRepository.findByCallRoomIdAndUserId(room.getId(), current.getId())
                .orElseThrow(() -> forbidden("You are not a participant in this call."));
        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        return toResponse(room, current, participant, participants);
    }

    @Override
    @Transactional
    public CallResponse acceptInvitation(Long callId) {
        User current = authService.getCurrentUser();
        CallRoom room = findRoom(callId);
        requireActive(room);
        CallInvitation invitation = callInvitationRepository
                .findByCallRoomIdAndInviteeIdAndStatus(callId, current.getId(), CallInvitationStatus.PENDING)
                .orElseThrow(() -> notFound("No pending call invitation found."));
        CallParticipant participant = getParticipant(room, current);

        Instant now = Instant.now();
        if (invitation.getExpiresAt() != null && invitation.getExpiresAt().isBefore(now)) {
            // Leave cleanup to the scheduled job / token endpoint so the
            // transaction is not rolled back after broadcasting events.
            throw new CustomMessageException("Call invitation has expired.", HttpStatus.CONFLICT.value());
        }

        invitation.setStatus(CallInvitationStatus.ACCEPTED);
        invitation.setRespondedAt(now);
        callInvitationRepository.save(invitation);
        participant.setStatus(CallParticipantStatus.ACCEPTED);
        callParticipantRepository.save(participant);

        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        broadcastCallUpdate(room, current, participants);
        return toResponse(room, current, participant, participants);
    }

    @Override
    @Transactional
    public CallResponse rejectInvitation(Long callId) {
        User current = authService.getCurrentUser();
        CallRoom room = findRoom(callId);
        requireActive(room);
        CallInvitation invitation = callInvitationRepository
                .findByCallRoomIdAndInviteeIdAndStatus(callId, current.getId(), CallInvitationStatus.PENDING)
                .orElseThrow(() -> notFound("No pending call invitation found."));
        CallParticipant participant = getParticipant(room, current);

        Instant now = Instant.now();
        invitation.setStatus(CallInvitationStatus.REJECTED);
        invitation.setRespondedAt(now);
        callInvitationRepository.save(invitation);

        participant.setStatus(CallParticipantStatus.REJECTED);
        participant.setLeftAt(now);
        callParticipantRepository.save(participant);
        recordHistory(room, participant, CallHistoryOutcome.REJECTED, now);

        if (room.getType() == CallRoomType.DIRECT) {
            finalizeRoom(room, CallRoomStatus.ENDED, "rejected", current);
            List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
            return toResponse(room, current, participant, participants);
        }

        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        broadcastCallUpdate(room, current, participants);
        return toResponse(room, current, participant, participants);
    }

    @Override
    @Transactional
    public CallResponse cancelCall(Long callId) {
        User current = authService.getCurrentUser();
        CallRoom room = findRoom(callId);
        requireHost(room, current);
        if (room.getStatus() != CallRoomStatus.ACTIVE) {
            CallParticipant participant = getParticipant(room, current);
            List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
            return toResponse(room, current, participant, participants);
        }
        finalizeRoom(room, CallRoomStatus.CANCELLED, "cancelled", current);

        CallParticipant participant = getParticipant(room, current);
        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        return toResponse(room, current, participant, participants);
    }

    @Override
    @Transactional
    public CallResponse leaveCall(Long callId) {
        User current = authService.getCurrentUser();
        CallRoom room = findRoom(callId);
        CallParticipant participant = getParticipant(room, current);
        if (room.getStatus() != CallRoomStatus.ACTIVE) {
            List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
            return toResponse(room, current, participant, participants);
        }

        if (participant.getStatus() == CallParticipantStatus.LEFT
                || participant.getStatus() == CallParticipantStatus.REMOVED
                || participant.getStatus() == CallParticipantStatus.REJECTED
                || participant.getStatus() == CallParticipantStatus.MISSED) {
            List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
            return toResponse(room, current, participant, participants);
        }

        Instant now = Instant.now();
        participant.setStatus(CallParticipantStatus.LEFT);
        participant.setLeftAt(now);
        callParticipantRepository.save(participant);
        recordHistory(room, participant, CallHistoryOutcome.LEFT, now);
        liveKitService.removeParticipant(room.getRoomName(), identityFor(current));

        completeParticipantLeave(room, participant, current);
        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        return toResponse(room, current, participant, participants);
    }

    @Override
    @Transactional
    public CallResponse endCall(Long callId) {
        User current = authService.getCurrentUser();
        CallRoom room = findRoom(callId);
        requireHost(room, current);
        if (room.getStatus() == CallRoomStatus.ACTIVE) {
            finalizeRoom(room, CallRoomStatus.ENDED, "ended", current);
        }
        CallParticipant participant = getParticipant(room, current);
        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        return toResponse(room, current, participant, participants);
    }

    @Override
    @Transactional
    public CallResponse inviteParticipants(Long callId, CallInviteRequest request) {
        User current = authService.getCurrentUser();
        CallRoom room = findRoom(callId);
        requireHost(room, current);
        requireActive(room);
        if (room.getType() != CallRoomType.GROUP) {
            throw badRequest("Only group calls support additional invitations.");
        }
        Set<Long> inviteeIds = normalizeUserIds(request == null ? null : request.getParticipantIds(), current.getId());
        if (inviteeIds.isEmpty()) {
            throw badRequest("At least one participant is required.");
        }

        List<CallParticipant> existingParticipants = callParticipantRepository.findByCallRoomId(room.getId());
        long activeCount = existingParticipants.stream()
                .filter(p -> ACTIVE_PARTICIPANT_STATUSES.contains(p.getStatus()))
                .count();

        List<User> newInvitees = new ArrayList<>();
        for (Long inviteeId : inviteeIds) {
            Optional<CallParticipant> existing = existingParticipants.stream()
                    .filter(p -> p.getUser().getId().equals(inviteeId))
                    .findFirst();
            if (existing.isPresent() && ACTIVE_PARTICIPANT_STATUSES.contains(existing.get().getStatus())) {
                continue;
            }
            User invitee = userRepository.findById(inviteeId)
                    .orElseThrow(() -> notFound("User not found."));
            assertFriends(current, invitee, "You can only invite friends.");
            newInvitees.add(invitee);
        }
        if (newInvitees.isEmpty()) {
            return toResponse(room, current, getParticipant(room, current), existingParticipants);
        }
        if (activeCount + newInvitees.size() > room.getMaxParticipants()) {
            throw badRequest("Group call is full.");
        }

        Instant now = Instant.now();
        List<CallParticipant> participants = new ArrayList<>(existingParticipants);
        for (User invitee : newInvitees) {
            CallParticipant participant = callParticipantRepository
                    .findByCallRoomIdAndUserId(room.getId(), invitee.getId())
                    .orElse(null);
            if (participant == null) {
                participant = saveParticipant(room, invitee, CallParticipantRole.PARTICIPANT, CallParticipantStatus.INVITED, now);
            } else {
                participant.setStatus(CallParticipantStatus.INVITED);
                participant.setInvitedAt(now);
                participant.setJoinedAt(null);
                participant.setLeftAt(null);
                participant = callParticipantRepository.save(participant);
            }
            Long participantId = participant.getId();
            if (participants.stream().noneMatch(p -> p.getId().equals(participantId))) {
                participants.add(participant);
            }

            CallInvitation invitation = callInvitationRepository
                    .findFirstByCallRoomIdAndInviteeIdOrderByCreatedAtDesc(room.getId(), invitee.getId())
                    .orElse(null);
            if (invitation == null) {
                invitation = CallInvitation.builder()
                        .callRoom(room)
                        .inviter(current)
                        .invitee(invitee)
                        .status(CallInvitationStatus.PENDING)
                        .expiresAt(now.plusSeconds(invitationTtlSeconds()))
                        .build();
            } else {
                invitation.setInviter(current);
                invitation.setStatus(CallInvitationStatus.PENDING);
                invitation.setExpiresAt(now.plusSeconds(invitationTtlSeconds()));
                invitation.setRespondedAt(null);
            }
            invitation = callInvitationRepository.save(invitation);
            broadcastInvitation(room, invitation, participants);
        }

        broadcastCallUpdate(room, current, participants);
        CallParticipant currentParticipant = getParticipant(room, current);
        return toResponse(room, current, currentParticipant, participants);
    }

    @Override
    @Transactional
    public CallResponse removeParticipant(Long callId, Long participantUserId) {
        User current = authService.getCurrentUser();
        CallRoom room = findRoom(callId);
        requireHost(room, current);
        requireActive(room);
        if (room.getType() != CallRoomType.GROUP) {
            throw badRequest("Only group calls support removing participants.");
        }
        if (participantUserId == null || participantUserId.equals(current.getId())) {
            throw badRequest("You cannot remove yourself from the call.");
        }
        CallParticipant target = callParticipantRepository.findByCallRoomIdAndUserId(room.getId(), participantUserId)
                .orElseThrow(() -> notFound("Participant not found in this call."));
        if (target.getStatus() == CallParticipantStatus.LEFT
                || target.getStatus() == CallParticipantStatus.REMOVED
                || target.getStatus() == CallParticipantStatus.REJECTED
                || target.getStatus() == CallParticipantStatus.MISSED) {
            throw badRequest("Participant is no longer active in this call.");
        }

        Instant now = Instant.now();
        target.setStatus(CallParticipantStatus.REMOVED);
        target.setLeftAt(now);
        callParticipantRepository.save(target);
        recordHistory(room, target, CallHistoryOutcome.REMOVED, now);

        callInvitationRepository
                .findFirstByCallRoomIdAndInviteeIdOrderByCreatedAtDesc(room.getId(), participantUserId)
                .filter(inv -> inv.getStatus() == CallInvitationStatus.PENDING)
                .ifPresent(inv -> {
                    inv.setStatus(CallInvitationStatus.CANCELLED);
                    inv.setRespondedAt(now);
                    callInvitationRepository.save(inv);
                });

        liveKitService.removeParticipant(room.getRoomName(), identityFor(target.getUser()));
        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        broadcastCallUpdate(room, current, participants);
        return toResponse(room, current, getParticipant(room, current), participants);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CallIncomingResponse> getPendingInvitations() {
        User current = authService.getCurrentUser();
        Instant now = Instant.now();
        List<CallInvitation> invitations = callInvitationRepository
                .findByInviteeIdAndStatus(current.getId(), CallInvitationStatus.PENDING);
        List<CallIncomingResponse> result = new ArrayList<>();
        for (CallInvitation invitation : invitations) {
            CallRoom room = invitation.getCallRoom();
            if (room == null || room.getStatus() != CallRoomStatus.ACTIVE) {
                continue;
            }
            if (invitation.getExpiresAt() != null && invitation.getExpiresAt().isBefore(now)) {
                continue;
            }
            CallParticipant participant = callParticipantRepository
                    .findByCallRoomIdAndUserId(room.getId(), current.getId())
                    .orElse(null);
            if (participant == null) {
                continue;
            }
            List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
            result.add(CallIncomingResponse.builder()
                    .invitation(toInvitationResponse(invitation))
                    .call(toResponse(room, current, participant, participants))
                    .build());
        }
        result.sort(Comparator.comparing(item -> item.getCall().getCreatedAt(), Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

    @Override
    @Transactional
    public CallTokenResponse issueToken(Long callId) {
        liveKitService.requireConfigured();
        User current = authService.getCurrentUser();
        CallRoom room = findRoom(callId);
        if (room.getStatus() != CallRoomStatus.ACTIVE) {
            throw new CustomMessageException("Call has ended.", HttpStatus.CONFLICT.value());
        }
        CallParticipant participant = getParticipant(room, current);

        if (participant.getStatus() == CallParticipantStatus.INVITED) {
            CallInvitation invitation = callInvitationRepository
                    .findFirstByCallRoomIdAndInviteeIdOrderByCreatedAtDesc(room.getId(), current.getId())
                    .orElse(null);
            if (invitation != null && invitation.getStatus() == CallInvitationStatus.PENDING
                    && invitation.getExpiresAt() != null && invitation.getExpiresAt().isBefore(Instant.now())) {
                throw new CustomMessageException("Call invitation has expired.", HttpStatus.CONFLICT.value());
            }
            throw forbidden("Accept the call invitation before joining.");
        }
        if (participant.getStatus() == CallParticipantStatus.ACCEPTED) {
            CallInvitation invitation = callInvitationRepository
                    .findFirstByCallRoomIdAndInviteeIdOrderByCreatedAtDesc(room.getId(), current.getId())
                    .orElse(null);
            if (invitation != null && invitation.getStatus() != CallInvitationStatus.ACCEPTED) {
                throw forbidden("You must accept the call invitation before joining.");
            }
            participant.setStatus(CallParticipantStatus.JOINED);
            if (participant.getJoinedAt() == null) {
                participant.setJoinedAt(Instant.now());
            }
            callParticipantRepository.save(participant);
        } else if (participant.getStatus() != CallParticipantStatus.JOINED) {
            throw forbidden("You are not allowed to join this call.");
        }

        String identity = identityFor(current);
        LiveKitService.IssuedToken issued = liveKitService.generateJoinToken(
                room.getRoomName(),
                identity,
                displayName(current),
                "{\"userId\":" + current.getId() + "}"
        );

        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        broadcastCallUpdate(room, current, participants);
        return CallTokenResponse.builder()
                .token(issued.token())
                .url(liveKitService.getClientUrl())
                .roomName(room.getRoomName())
                .identity(identity)
                .name(displayName(current))
                .expiresAt(issued.expiresAt())
                .call(toResponse(room, current, participant, participants))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CallHistoryResponse> getHistory(int page, int size) {
        User current = authService.getCurrentUser();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        Page<CallHistory> result = callHistoryRepository.findByUserIdOrderByCreatedAtDescIdDesc(
                current.getId(),
                PageRequest.of(safePage, safeSize)
        );
        return PageResponse.<CallHistoryResponse>builder()
                .content(result.getContent().stream().map(this::toHistoryResponse).toList())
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
    public void handleWebhook(String body, String authHeader) {
        LivekitWebhook.WebhookEvent event = liveKitService.verifyWebhook(body, authHeader);
        String eventType = event.getEvent();
        if (eventType == null || !event.hasRoom()) {
            return;
        }
        String roomName = event.getRoom().getName();
        if (roomName == null || roomName.isBlank()) {
            return;
        }
        CallRoom room = callRoomRepository.findByRoomName(roomName).orElse(null);
        if (room == null) {
            return;
        }

        if ("room_finished".equals(eventType)) {
            if (room.getStatus() == CallRoomStatus.ACTIVE) {
                finalizeRoom(room, CallRoomStatus.ENDED, "room-finished", null);
            }
            return;
        }

        if ("participant_left".equals(eventType) && event.hasParticipant()) {
            Long userId = parseUserId(event.getParticipant().getIdentity());
            if (userId == null || room.getStatus() != CallRoomStatus.ACTIVE) {
                return;
            }
            CallParticipant participant = callParticipantRepository
                    .findByCallRoomIdAndUserId(room.getId(), userId)
                    .orElse(null);
            if (participant == null) {
                return;
            }
            if (participant.getStatus() != CallParticipantStatus.JOINED
                    && participant.getStatus() != CallParticipantStatus.ACCEPTED) {
                return;
            }
            Instant now = Instant.now();
            participant.setStatus(CallParticipantStatus.LEFT);
            participant.setLeftAt(now);
            callParticipantRepository.save(participant);
            recordHistory(room, participant, CallHistoryOutcome.LEFT, now);
            completeParticipantLeave(room, participant, participant.getUser());
            return;
        }

        if ("participant_joined".equals(eventType) && event.hasParticipant()) {
            Long userId = parseUserId(event.getParticipant().getIdentity());
            if (userId == null || room.getStatus() != CallRoomStatus.ACTIVE) {
                return;
            }
            CallParticipant participant = callParticipantRepository
                    .findByCallRoomIdAndUserId(room.getId(), userId)
                    .orElse(null);
            if (participant != null && participant.getStatus() == CallParticipantStatus.ACCEPTED) {
                participant.setStatus(CallParticipantStatus.JOINED);
                if (participant.getJoinedAt() == null) {
                    participant.setJoinedAt(Instant.now());
                }
                callParticipantRepository.save(participant);
                broadcastCallUpdate(room, participant.getUser());
            }
        }
    }

    @Override
    @Transactional
    public void cleanupExpiredCalls() {
        Instant now = Instant.now();
        List<CallInvitation> expired = callInvitationRepository
                .findByStatusAndExpiresAtBefore(CallInvitationStatus.PENDING, now);
        Set<Long> affectedRoomIds = new LinkedHashSet<>();
        for (CallInvitation invitation : expired) {
            invitation.setStatus(CallInvitationStatus.EXPIRED);
            invitation.setRespondedAt(now);
            callInvitationRepository.save(invitation);
            CallRoom room = invitation.getCallRoom();
            if (room == null) {
                continue;
            }
            affectedRoomIds.add(room.getId());
            CallParticipant participant = callParticipantRepository
                    .findByCallRoomIdAndUserId(room.getId(), invitation.getInvitee().getId())
                    .orElse(null);
            if (participant != null && participant.getStatus() == CallParticipantStatus.INVITED) {
                participant.setStatus(CallParticipantStatus.MISSED);
                participant.setLeftAt(now);
                callParticipantRepository.save(participant);
            }
        }

        for (Long roomId : affectedRoomIds) {
            CallRoom room = callRoomRepository.findWithHostById(roomId).orElse(null);
            if (room == null || room.getStatus() != CallRoomStatus.ACTIVE) {
                continue;
            }
            if (room.getType() == CallRoomType.DIRECT) {
                List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
                boolean inviteeAnswered = participants.stream()
                        .anyMatch(p -> !p.getUser().getId().equals(room.getHost().getId())
                                && (p.getStatus() == CallParticipantStatus.ACCEPTED
                                || p.getStatus() == CallParticipantStatus.JOINED));
                if (!inviteeAnswered) {
                    finalizeRoom(room, CallRoomStatus.CANCELLED, "no-answer", null);
                }
            } else {
                broadcastCallUpdate(room, null);
            }
        }

        List<CallRoom> staleRooms = callRoomRepository.findByStatusAndCreatedAtBefore(
                CallRoomStatus.ACTIVE,
                now.minus(Duration.ofHours(12))
        );
        for (CallRoom room : staleRooms) {
            finalizeRoom(room, CallRoomStatus.ENDED, "stale-timeout", null);
        }
    }

    private void completeParticipantLeave(CallRoom room, CallParticipant participant, User actor) {
        if (room.getType() == CallRoomType.DIRECT) {
            finalizeRoom(room, CallRoomStatus.ENDED, "participant-left", actor);
            return;
        }

        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        Optional<CallParticipant> nextHost = participants.stream()
                .filter(p -> !p.getId().equals(participant.getId()))
                .filter(p -> p.getStatus() == CallParticipantStatus.ACCEPTED
                        || p.getStatus() == CallParticipantStatus.JOINED)
                .min(Comparator.comparing(CallParticipant::getInvitedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())));

        if (nextHost.isEmpty()) {
            finalizeRoom(room, CallRoomStatus.ENDED, "last-participant-left", actor);
            return;
        }

        if (participant.getRole() == CallParticipantRole.HOST) {
            participant.setRole(CallParticipantRole.PARTICIPANT);
            callParticipantRepository.save(participant);
            CallParticipant newHost = nextHost.get();
            newHost.setRole(CallParticipantRole.HOST);
            callParticipantRepository.save(newHost);
            room.setHost(newHost.getUser());
            callRoomRepository.save(room);
        }
        broadcastCallUpdate(room, actor, participants);
    }

    private void finalizeRoom(CallRoom room, CallRoomStatus finalStatus, String reason, User actor) {
        if (room.getStatus() != CallRoomStatus.ACTIVE) {
            return;
        }
        Instant now = Instant.now();
        room.setStatus(finalStatus);
        room.setEndedAt(now);
        room.setEndReason(truncate(reason, 120));
        room = callRoomRepository.save(room);

        List<CallInvitation> pendingInvitations = callInvitationRepository
                .findByCallRoomIdAndStatus(room.getId(), CallInvitationStatus.PENDING);
        for (CallInvitation invitation : pendingInvitations) {
            invitation.setStatus(CallInvitationStatus.CANCELLED);
            invitation.setRespondedAt(now);
            callInvitationRepository.save(invitation);
        }

        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        for (CallParticipant participant : participants) {
            CallHistoryOutcome outcome = resolveOutcome(participant, finalStatus, reason);
            if (participant.getStatus() == CallParticipantStatus.JOINED) {
                participant.setStatus(CallParticipantStatus.LEFT);
                if (participant.getLeftAt() == null) {
                    participant.setLeftAt(now);
                }
            } else if (participant.getStatus() == CallParticipantStatus.INVITED
                    || participant.getStatus() == CallParticipantStatus.ACCEPTED) {
                participant.setStatus(CallParticipantStatus.MISSED);
                if (participant.getLeftAt() == null) {
                    participant.setLeftAt(now);
                }
            }
            callParticipantRepository.save(participant);
            recordHistory(room, participant, outcome, now);
        }

        broadcastCallEnded(room, reason, actor, participants);
        if (!"room-finished".equals(reason)) {
            liveKitService.deleteRoom(room.getRoomName());
        }
    }

    private CallHistoryOutcome resolveOutcome(
            CallParticipant participant,
            CallRoomStatus finalStatus,
            String reason
    ) {
        if (participant.getStatus() == CallParticipantStatus.REJECTED) {
            return CallHistoryOutcome.REJECTED;
        }
        if (participant.getStatus() == CallParticipantStatus.REMOVED) {
            return CallHistoryOutcome.REMOVED;
        }
        if (participant.getStatus() == CallParticipantStatus.LEFT) {
            return CallHistoryOutcome.LEFT;
        }
        if (participant.getStatus() == CallParticipantStatus.MISSED) {
            return CallHistoryOutcome.MISSED;
        }
        if (participant.getStatus() == CallParticipantStatus.INVITED
                || participant.getStatus() == CallParticipantStatus.ACCEPTED) {
            return CallHistoryOutcome.MISSED;
        }
        if (finalStatus == CallRoomStatus.CANCELLED) {
            return CallHistoryOutcome.CANCELLED;
        }
        if (finalStatus == CallRoomStatus.ENDED
                && ("rejected".equals(reason) || "cancelled".equals(reason) || "no-answer".equals(reason))) {
            return CallHistoryOutcome.CANCELLED;
        }
        return CallHistoryOutcome.COMPLETED;
    }

    private void recordHistory(
            CallRoom room,
            CallParticipant participant,
            CallHistoryOutcome outcome,
            Instant leftAtFallback
    ) {
        Long roomId = room.getId();
        Long userId = participant.getUser().getId();
        if (callHistoryRepository.existsByCallRoomIdAndUserId(roomId, userId)) {
            return;
        }
        Instant joinedAt = participant.getJoinedAt();
        Instant leftAt = participant.getLeftAt() != null ? participant.getLeftAt() : leftAtFallback;
        if (leftAt == null) {
            leftAt = room.getEndedAt() != null ? room.getEndedAt() : Instant.now();
        }
        long durationSeconds = 0;
        if (joinedAt != null) {
            durationSeconds = Math.max(0, Duration.between(joinedAt, leftAt).getSeconds());
        }
        callHistoryRepository.save(CallHistory.builder()
                .callRoom(room)
                .user(participant.getUser())
                .outcome(outcome)
                .joined(joinedAt != null)
                .joinedAt(joinedAt)
                .leftAt(leftAt)
                .durationSeconds(durationSeconds)
                .build());
    }

    private void broadcastInvitation(
            CallRoom room,
            CallInvitation invitation,
            List<CallParticipant> participants
    ) {
        CallParticipant inviteeParticipant = participants.stream()
                .filter(p -> p.getUser().getId().equals(invitation.getInvitee().getId()))
                .findFirst()
                .orElse(null);
        if (inviteeParticipant == null) {
            return;
        }
        CallResponse call = toResponse(room, invitation.getInvitee(), inviteeParticipant, participants);
        callRealtimeService.sendToUser(invitation.getInvitee().getEmail(), CallRealtimeEvent.builder()
                .eventType("CALL_INVITATION")
                .call(call)
                .invitation(toInvitationResponse(invitation))
                .actor(toAuthor(invitation.getInviter()))
                .build());
    }

    private void broadcastCallUpdate(CallRoom room, User actor) {
        broadcastCallUpdate(room, actor, callParticipantRepository.findByCallRoomId(room.getId()));
    }

    private void broadcastCallUpdate(CallRoom room, User actor, List<CallParticipant> participants) {
        AuthorResponse actorResponse = actor == null ? null : toAuthor(actor);
        for (CallParticipant participant : participants) {
            CallResponse call = toResponse(room, participant.getUser(), participant, participants);
            callRealtimeService.sendToUser(participant.getUser().getEmail(), CallRealtimeEvent.builder()
                    .eventType("CALL_UPDATED")
                    .call(call)
                    .actor(actorResponse)
                    .build());
        }
    }

    private void broadcastCallEnded(
            CallRoom room,
            String reason,
            User actor,
            List<CallParticipant> participants
    ) {
        AuthorResponse actorResponse = actor == null ? null : toAuthor(actor);
        for (CallParticipant participant : participants) {
            CallResponse call = toResponse(room, participant.getUser(), participant, participants);
            callRealtimeService.sendToUser(participant.getUser().getEmail(), CallRealtimeEvent.builder()
                    .eventType("CALL_ENDED")
                    .call(call)
                    .reason(reason)
                    .actor(actorResponse)
                    .build());
        }
    }

    private CallResponse toResponse(
            CallRoom room,
            User viewer,
            CallParticipant viewerParticipant,
            List<CallParticipant> participants
    ) {
        boolean active = room.getStatus() == CallRoomStatus.ACTIVE;
        boolean isHost = viewerParticipant != null && viewerParticipant.getRole() == CallParticipantRole.HOST;
        CallParticipantStatus myStatus = viewerParticipant == null ? null : viewerParticipant.getStatus();
        boolean canJoin = active && viewerParticipant != null
                && (myStatus == CallParticipantStatus.JOINED || myStatus == CallParticipantStatus.ACCEPTED);
        boolean canEnd = active && isHost;
        boolean canCancel = active && isHost;
        boolean canInvite = active && isHost && room.getType() == CallRoomType.GROUP;

        return CallResponse.builder()
                .id(room.getId())
                .roomName(room.getRoomName())
                .type(room.getType())
                .callType(room.getCallType())
                .title(room.getTitle())
                .status(room.getStatus())
                .host(toAuthor(room.getHost()))
                .participants(participants.stream().map(this::toParticipantResponse).toList())
                .maxParticipants(room.getMaxParticipants())
                .myRole(viewerParticipant == null ? null : viewerParticipant.getRole())
                .myStatus(myStatus)
                .canJoin(canJoin)
                .canEnd(canEnd)
                .canCancel(canCancel)
                .canInvite(canInvite)
                .createdAt(room.getCreatedAt())
                .endedAt(room.getEndedAt())
                .endReason(room.getEndReason())
                .build();
    }

    private CallParticipantResponse toParticipantResponse(CallParticipant participant) {
        User user = participant.getUser();
        return CallParticipantResponse.builder()
                .userId(user.getId())
                .username(user.getFullName())
                .nickname(user.getNickname())
                .profile(user.getProfile())
                .verified(user.isVerified())
                .role(participant.getRole())
                .status(participant.getStatus())
                .invitedAt(participant.getInvitedAt())
                .joinedAt(participant.getJoinedAt())
                .leftAt(participant.getLeftAt())
                .build();
    }

    private CallInvitationResponse toInvitationResponse(CallInvitation invitation) {
        return CallInvitationResponse.builder()
                .id(invitation.getId())
                .callId(invitation.getCallRoom() == null ? null : invitation.getCallRoom().getId())
                .inviter(toAuthor(invitation.getInviter()))
                .invitee(toAuthor(invitation.getInvitee()))
                .status(invitation.getStatus())
                .expiresAt(invitation.getExpiresAt())
                .createdAt(invitation.getCreatedAt())
                .respondedAt(invitation.getRespondedAt())
                .build();
    }

    private CallHistoryResponse toHistoryResponse(CallHistory history) {
        CallRoom room = history.getCallRoom();
        List<CallParticipant> participants = callParticipantRepository.findByCallRoomId(room.getId());
        return CallHistoryResponse.builder()
                .id(history.getId())
                .callId(room.getId())
                .roomName(room.getRoomName())
                .type(room.getType())
                .callType(room.getCallType())
                .title(room.getTitle())
                .host(toAuthor(room.getHost()))
                .participants(participants.stream().map(p -> toAuthor(p.getUser())).toList())
                .outcome(history.getOutcome())
                .joined(history.isJoined())
                .joinedAt(history.getJoinedAt())
                .leftAt(history.getLeftAt())
                .durationSeconds(history.getDurationSeconds())
                .endedAt(room.getEndedAt())
                .createdAt(history.getCreatedAt())
                .build();
    }

    private CallParticipant saveParticipant(
            CallRoom room,
            User user,
            CallParticipantRole role,
            CallParticipantStatus status,
            Instant now
    ) {
        return callParticipantRepository.save(CallParticipant.builder()
                .callRoom(room)
                .user(user)
                .role(role)
                .status(status)
                .invitedAt(now)
                .joinedAt(status == CallParticipantStatus.JOINED ? now : null)
                .build());
    }

    private List<User> resolveInvitees(User host, Set<Long> inviteeIds) {
        List<User> invitees = new ArrayList<>();
        for (Long inviteeId : inviteeIds) {
            User invitee = userRepository.findById(inviteeId)
                    .orElseThrow(() -> notFound("User not found."));
            assertFriends(host, invitee, "You can only invite friends.");
            invitees.add(invitee);
        }
        return invitees;
    }

    private void assertFriends(User actor, User target, String message) {
        if (!friendRequestRepository.existsAcceptedFriendship(
                actor.getId(), target.getId(), FriendRequestStatus.ACCEPTED
        )) {
            throw forbidden(message);
        }
    }

    private Set<Long> normalizeUserIds(List<Long> userIds, Long selfId) {
        Set<Long> normalized = new LinkedHashSet<>();
        if (userIds == null) {
            return normalized;
        }
        for (Long userId : userIds) {
            if (userId != null && !userId.equals(selfId)) {
                normalized.add(userId);
            }
        }
        return normalized;
    }

    private CallRoom findRoom(Long callId) {
        if (callId == null) {
            throw notFound("Call not found.");
        }
        return callRoomRepository.findWithHostById(callId)
                .orElseThrow(() -> notFound("Call not found."));
    }

    private void requireActive(CallRoom room) {
        if (room.getStatus() != CallRoomStatus.ACTIVE) {
            throw new CustomMessageException("Call has ended.", HttpStatus.CONFLICT.value());
        }
    }

    private void requireHost(CallRoom room, User user) {
        if (room.getHost() == null || !Objects.equals(room.getHost().getId(), user.getId())) {
            throw forbidden("Only the call host can perform this action.");
        }
    }

    private CallParticipant getParticipant(CallRoom room, User user) {
        return callParticipantRepository.findByCallRoomIdAndUserId(room.getId(), user.getId())
                .orElseThrow(() -> forbidden("You are not a participant in this call."));
    }

    private AuthorResponse toAuthor(User user) {
        if (user == null) {
            return null;
        }
        return new AuthorResponse(
                user.getId(),
                user.getFullName(),
                user.getNickname(),
                user.getProfile(),
                user.isVerified()
        );
    }

    private String displayName(User user) {
        String fullName = user.getFullName();
        if (fullName != null && !fullName.isBlank() && !fullName.contains("@")) {
            return fullName;
        }
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname().replaceFirst("^@+", "");
        }
        return fullName == null || fullName.isBlank() ? "khsocial user" : fullName;
    }

    private String identityFor(User user) {
        return "user_" + user.getId();
    }

    private Long parseUserId(String identity) {
        if (identity == null || !identity.startsWith("user_")) {
            return null;
        }
        try {
            return Long.parseLong(identity.substring("user_".length()));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String generateRoomName() {
        return "call_" + UUID.randomUUID().toString().replace("-", "");
    }

    private long invitationTtlSeconds() {
        return Math.max(15, liveKitProperties.getInvitationTtlSeconds());
    }

    private int maxGroupParticipants() {
        return Math.max(2, liveKitProperties.getMaxGroupParticipants());
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private CustomMessageException badRequest(String message) {
        return new CustomMessageException(message, HttpStatus.BAD_REQUEST.value());
    }

    private CustomMessageException forbidden(String message) {
        return new CustomMessageException(message, HttpStatus.FORBIDDEN.value());
    }

    private CustomMessageException notFound(String message) {
        return new CustomMessageException(message, HttpStatus.NOT_FOUND.value());
    }
}
