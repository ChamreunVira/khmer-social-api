package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.config.LiveKitProperties;
import com.kh.chamreunvira.springboot.dto.CallDirectRequest;
import com.kh.chamreunvira.springboot.dto.CallGroupRequest;
import com.kh.chamreunvira.springboot.dto.CallRealtimeEvent;
import com.kh.chamreunvira.springboot.dto.CallResponse;
import com.kh.chamreunvira.springboot.dto.CallTokenResponse;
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
import com.kh.chamreunvira.springboot.service.impl.CallServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CallServiceTest {

    @Mock
    private CallRoomRepository callRoomRepository;
    @Mock
    private CallParticipantRepository callParticipantRepository;
    @Mock
    private CallInvitationRepository callInvitationRepository;
    @Mock
    private CallHistoryRepository callHistoryRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private FriendRequestRepository friendRequestRepository;
    @Mock
    private AuthService authService;
    @Mock
    private LiveKitService liveKitService;
    @Mock
    private CallRealtimeService callRealtimeService;
    @Mock
    private LiveKitProperties liveKitProperties;

    @InjectMocks
    private CallServiceImpl callService;

    private User alice;
    private User bob;
    private User carol;
    private AtomicLong idSequence;

    @BeforeEach
    void setUp() {
        alice = user(1L, "Alice", "alice", "alice@example.com");
        bob = user(2L, "Bob", "bob", "bob@example.com");
        carol = user(3L, "Carol", "carol", "carol@example.com");
        idSequence = new AtomicLong(500L);

        when(liveKitProperties.getInvitationTtlSeconds()).thenReturn(60L);
        when(liveKitProperties.getMaxGroupParticipants()).thenReturn(20);
        when(liveKitService.getClientUrl()).thenReturn("wss://test.livekit.cloud");

        when(callRoomRepository.save(any(CallRoom.class))).thenAnswer(invocation -> {
            CallRoom room = invocation.getArgument(0);
            if (room.getId() == null) room.setId(100L);
            if (room.getCreatedAt() == null) room.setCreatedAt(Instant.now());
            return room;
        });
        when(callParticipantRepository.save(any(CallParticipant.class))).thenAnswer(invocation -> {
            CallParticipant participant = invocation.getArgument(0);
            if (participant.getId() == null) participant.setId(idSequence.getAndIncrement());
            if (participant.getInvitedAt() == null) participant.setInvitedAt(Instant.now());
            return participant;
        });
        when(callInvitationRepository.save(any(CallInvitation.class))).thenAnswer(invocation -> {
            CallInvitation invitation = invocation.getArgument(0);
            if (invitation.getId() == null) invitation.setId(idSequence.getAndIncrement());
            if (invitation.getCreatedAt() == null) invitation.setCreatedAt(Instant.now());
            return invitation;
        });
        when(callHistoryRepository.save(any(CallHistory.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void startDirectCall_createsRoomInvitationAndNotifiesInvitee() {
        when(authService.getCurrentUser()).thenReturn(alice);
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(friendRequestRepository.existsAcceptedFriendship(
                1L, 2L, FriendRequestStatus.ACCEPTED)).thenReturn(true);

        CallResponse response = callService.startDirectCall(
                CallDirectRequest.builder()
                        .inviteeId(2L)
                        .callType(CallMediaType.VIDEO)
                        .build()
        );

        assertNotNull(response);
        assertEquals(100L, response.getId());
        assertEquals(CallRoomType.DIRECT, response.getType());
        assertEquals(CallMediaType.VIDEO, response.getCallType());
        assertEquals(CallRoomStatus.ACTIVE, response.getStatus());
        assertEquals(1L, response.getHost().getUserId());
        assertEquals(2, response.getParticipants().size());
        assertEquals(CallParticipantRole.HOST, response.getMyRole());
        assertEquals(CallParticipantStatus.JOINED, response.getMyStatus());
        assertTrue(response.isCanJoin());
        assertTrue(response.isCanEnd());
        assertTrue(response.isCanCancel());
        assertFalse(response.isCanInvite());

        verify(callInvitationRepository).save(any(CallInvitation.class));
        verify(callRealtimeService).sendToUser(eq("bob@example.com"), any(CallRealtimeEvent.class));
    }

    @Test
    void startDirectCall_rejectsNonFriend() {
        when(authService.getCurrentUser()).thenReturn(alice);
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(friendRequestRepository.existsAcceptedFriendship(
                1L, 2L, FriendRequestStatus.ACCEPTED)).thenReturn(false);

        CustomMessageException exception = assertThrows(
                CustomMessageException.class,
                () -> callService.startDirectCall(
                        CallDirectRequest.builder().inviteeId(2L).build()
                )
        );

        assertEquals(403, exception.getStatus());
        verify(callRoomRepository, never()).save(any(CallRoom.class));
        verify(callRealtimeService, never()).sendToUser(anyString(), any(CallRealtimeEvent.class));
    }

    @Test
    void createGroupCall_invitesAllFriends() {
        when(authService.getCurrentUser()).thenReturn(alice);
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(userRepository.findById(3L)).thenReturn(Optional.of(carol));
        when(friendRequestRepository.existsAcceptedFriendship(
                1L, 2L, FriendRequestStatus.ACCEPTED)).thenReturn(true);
        when(friendRequestRepository.existsAcceptedFriendship(
                1L, 3L, FriendRequestStatus.ACCEPTED)).thenReturn(true);

        CallResponse response = callService.createGroupCall(
                CallGroupRequest.builder()
                        .title("Study group")
                        .callType(CallMediaType.AUDIO)
                        .participantIds(List.of(2L, 3L, 1L))
                        .build()
        );

        assertEquals(CallRoomType.GROUP, response.getType());
        assertEquals("Study group", response.getTitle());
        assertEquals(CallMediaType.AUDIO, response.getCallType());
        assertEquals(3, response.getParticipants().size());
        assertTrue(response.isCanInvite());
        verify(callRealtimeService, times(2)).sendToUser(anyString(), any(CallRealtimeEvent.class));
    }

    @Test
    void issueToken_rejectsUnacceptedInvitation() {
        CallRoom room = directRoom();
        CallParticipant bobParticipant = participant(room, bob, CallParticipantRole.PARTICIPANT, CallParticipantStatus.INVITED);
        CallInvitation invitation = CallInvitation.builder()
                .id(10L)
                .callRoom(room)
                .inviter(alice)
                .invitee(bob)
                .status(CallInvitationStatus.PENDING)
                .expiresAt(Instant.now().plusSeconds(60))
                .build();

        when(authService.getCurrentUser()).thenReturn(bob);
        when(callRoomRepository.findWithHostById(100L)).thenReturn(Optional.of(room));
        when(callParticipantRepository.findByCallRoomIdAndUserId(100L, 2L))
                .thenReturn(Optional.of(bobParticipant));
        when(callInvitationRepository.findFirstByCallRoomIdAndInviteeIdOrderByCreatedAtDesc(100L, 2L))
                .thenReturn(Optional.of(invitation));

        CustomMessageException exception = assertThrows(
                CustomMessageException.class,
                () -> callService.issueToken(100L)
        );

        assertEquals(403, exception.getStatus());
        verify(liveKitService, never()).generateJoinToken(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void issueToken_issuesSignedTokenForAcceptedParticipantAndMarksJoined() {
        CallRoom room = directRoom();
        CallParticipant aliceParticipant = participant(room, alice, CallParticipantRole.HOST, CallParticipantStatus.JOINED);
        CallParticipant bobParticipant = participant(room, bob, CallParticipantRole.PARTICIPANT, CallParticipantStatus.ACCEPTED);
        CallInvitation invitation = CallInvitation.builder()
                .id(10L)
                .callRoom(room)
                .inviter(alice)
                .invitee(bob)
                .status(CallInvitationStatus.ACCEPTED)
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        Instant expiresAt = Instant.now().plusSeconds(3600);

        when(authService.getCurrentUser()).thenReturn(bob);
        when(callRoomRepository.findWithHostById(100L)).thenReturn(Optional.of(room));
        when(callParticipantRepository.findByCallRoomIdAndUserId(100L, 2L))
                .thenReturn(Optional.of(bobParticipant));
        when(callInvitationRepository.findFirstByCallRoomIdAndInviteeIdOrderByCreatedAtDesc(100L, 2L))
                .thenReturn(Optional.of(invitation));
        when(callParticipantRepository.findByCallRoomId(100L))
                .thenReturn(List.of(aliceParticipant, bobParticipant));
        when(liveKitService.generateJoinToken(
                eq(room.getRoomName()), eq("user_2"), eq("Bob"), anyString()))
                .thenReturn(new LiveKitService.IssuedToken("signed.jwt.value", expiresAt));

        CallTokenResponse response = callService.issueToken(100L);

        assertEquals("signed.jwt.value", response.getToken());
        assertEquals("wss://test.livekit.cloud", response.getUrl());
        assertEquals(room.getRoomName(), response.getRoomName());
        assertEquals("user_2", response.getIdentity());
        assertEquals("Bob", response.getName());
        assertEquals(expiresAt, response.getExpiresAt());
        assertEquals(CallParticipantStatus.JOINED, bobParticipant.getStatus());
        assertNotNull(bobParticipant.getJoinedAt());
        assertEquals(CallParticipantStatus.JOINED, response.getCall().getMyStatus());
        verify(callParticipantRepository, atLeastOnce()).save(bobParticipant);
        verify(callRealtimeService, atLeastOnce()).sendToUser(eq("bob@example.com"), any(CallRealtimeEvent.class));
    }

    @Test
    void rejectInvitation_endsDirectRoomAndBroadcastsEnded() {
        CallRoom room = directRoom();
        CallParticipant aliceParticipant = participant(room, alice, CallParticipantRole.HOST, CallParticipantStatus.JOINED);
        CallParticipant bobParticipant = participant(room, bob, CallParticipantRole.PARTICIPANT, CallParticipantStatus.INVITED);
        CallInvitation invitation = CallInvitation.builder()
                .id(10L)
                .callRoom(room)
                .inviter(alice)
                .invitee(bob)
                .status(CallInvitationStatus.PENDING)
                .expiresAt(Instant.now().plusSeconds(60))
                .build();

        when(authService.getCurrentUser()).thenReturn(bob);
        when(callRoomRepository.findWithHostById(100L)).thenReturn(Optional.of(room));
        when(callInvitationRepository.findByCallRoomIdAndInviteeIdAndStatus(
                100L, 2L, CallInvitationStatus.PENDING)).thenReturn(Optional.of(invitation));
        when(callParticipantRepository.findByCallRoomIdAndUserId(100L, 2L))
                .thenReturn(Optional.of(bobParticipant));
        when(callParticipantRepository.findByCallRoomId(100L))
                .thenReturn(new ArrayList<>(List.of(aliceParticipant, bobParticipant)));
        when(callInvitationRepository.findByCallRoomIdAndStatus(
                100L, CallInvitationStatus.PENDING)).thenReturn(List.of());

        CallResponse response = callService.rejectInvitation(100L);

        assertEquals(CallRoomStatus.ENDED, room.getStatus());
        assertEquals("rejected", room.getEndReason());
        assertEquals(CallInvitationStatus.REJECTED, invitation.getStatus());
        assertEquals(CallParticipantStatus.REJECTED, bobParticipant.getStatus());
        assertEquals(CallRoomStatus.ENDED, response.getStatus());
        verify(liveKitService).deleteRoom(room.getRoomName());
        verify(callRealtimeService, atLeastOnce()).sendToUser(anyString(), any(CallRealtimeEvent.class));
    }

    @Test
    void leaveCall_directParticipantEndsRoomAndDeletesLiveKitRoom() {
        CallRoom room = directRoom();
        CallParticipant aliceParticipant = participant(room, alice, CallParticipantRole.HOST, CallParticipantStatus.JOINED);
        CallParticipant bobParticipant = participant(room, bob, CallParticipantRole.PARTICIPANT, CallParticipantStatus.JOINED);

        when(authService.getCurrentUser()).thenReturn(bob);
        when(callRoomRepository.findWithHostById(100L)).thenReturn(Optional.of(room));
        when(callParticipantRepository.findByCallRoomIdAndUserId(100L, 2L))
                .thenReturn(Optional.of(bobParticipant));
        when(callParticipantRepository.findByCallRoomId(100L))
                .thenReturn(new ArrayList<>(List.of(aliceParticipant, bobParticipant)));
        when(callInvitationRepository.findByCallRoomIdAndStatus(
                100L, CallInvitationStatus.PENDING)).thenReturn(List.of());

        CallResponse response = callService.leaveCall(100L);

        assertEquals(CallParticipantStatus.LEFT, bobParticipant.getStatus());
        assertEquals(CallRoomStatus.ENDED, room.getStatus());
        assertEquals(CallRoomStatus.ENDED, response.getStatus());
        verify(liveKitService).removeParticipant(room.getRoomName(), "user_2");
        verify(liveKitService).deleteRoom(room.getRoomName());
        verify(callHistoryRepository, atLeastOnce()).save(any(CallHistory.class));
    }

    @Test
    void cancelCall_rejectsNonHost() {
        CallRoom room = directRoom();
        when(authService.getCurrentUser()).thenReturn(bob);
        when(callRoomRepository.findWithHostById(100L)).thenReturn(Optional.of(room));

        CustomMessageException exception = assertThrows(
                CustomMessageException.class,
                () -> callService.cancelCall(100L)
        );

        assertEquals(403, exception.getStatus());
        verify(callRoomRepository, never()).save(room);
    }

    @Test
    void cleanupExpiredCalls_cancelsUnansweredDirectCall() {
        CallRoom room = directRoom();
        CallParticipant aliceParticipant = participant(room, alice, CallParticipantRole.HOST, CallParticipantStatus.JOINED);
        CallParticipant bobParticipant = participant(room, bob, CallParticipantRole.PARTICIPANT, CallParticipantStatus.INVITED);
        CallInvitation expired = CallInvitation.builder()
                .id(10L)
                .callRoom(room)
                .inviter(alice)
                .invitee(bob)
                .status(CallInvitationStatus.PENDING)
                .expiresAt(Instant.now().minusSeconds(5))
                .build();

        when(callInvitationRepository.findByStatusAndExpiresAtBefore(
                eq(CallInvitationStatus.PENDING), any(Instant.class))).thenReturn(List.of(expired));
        when(callParticipantRepository.findByCallRoomIdAndUserId(100L, 2L))
                .thenReturn(Optional.of(bobParticipant));
        when(callRoomRepository.findWithHostById(100L)).thenReturn(Optional.of(room));
        when(callParticipantRepository.findByCallRoomId(100L))
                .thenReturn(new ArrayList<>(List.of(aliceParticipant, bobParticipant)));
        when(callInvitationRepository.findByCallRoomIdAndStatus(
                100L, CallInvitationStatus.PENDING)).thenReturn(List.of());
        when(callRoomRepository.findByStatusAndCreatedAtBefore(any(), any(Instant.class)))
                .thenReturn(List.of());

        callService.cleanupExpiredCalls();

        assertEquals(CallInvitationStatus.EXPIRED, expired.getStatus());
        assertEquals(CallParticipantStatus.MISSED, bobParticipant.getStatus());
        assertEquals(CallRoomStatus.CANCELLED, room.getStatus());
        assertEquals("no-answer", room.getEndReason());
        verify(liveKitService).deleteRoom(room.getRoomName());
    }

    private CallRoom directRoom() {
        return CallRoom.builder()
                .id(100L)
                .roomName("call_test_room")
                .type(CallRoomType.DIRECT)
                .callType(CallMediaType.VIDEO)
                .status(CallRoomStatus.ACTIVE)
                .host(alice)
                .maxParticipants(2)
                .createdAt(Instant.now())
                .build();
    }

    private CallParticipant participant(
            CallRoom room,
            User user,
            CallParticipantRole role,
            CallParticipantStatus status
    ) {
        return CallParticipant.builder()
                .id(idSequence.getAndIncrement())
                .callRoom(room)
                .user(user)
                .role(role)
                .status(status)
                .invitedAt(Instant.now())
                .joinedAt(status == CallParticipantStatus.JOINED ? Instant.now() : null)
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
