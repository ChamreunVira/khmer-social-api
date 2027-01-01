package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.enumz.CallInvitationStatus;
import com.kh.chamreunvira.springboot.model.CallInvitation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CallInvitationRepository extends JpaRepository<CallInvitation, Long> {

    @EntityGraph(attributePaths = {"callRoom", "callRoom.host", "inviter", "invitee"})
    Optional<CallInvitation> findByCallRoomIdAndInviteeIdAndStatus(
            Long callRoomId,
            Long inviteeId,
            CallInvitationStatus status
    );

    @EntityGraph(attributePaths = {"callRoom", "callRoom.host", "inviter", "invitee"})
    Optional<CallInvitation> findFirstByCallRoomIdAndInviteeIdOrderByCreatedAtDesc(
            Long callRoomId,
            Long inviteeId
    );

    @EntityGraph(attributePaths = {"callRoom", "callRoom.host", "inviter", "invitee"})
    List<CallInvitation> findByCallRoomIdAndStatus(Long callRoomId, CallInvitationStatus status);

    @EntityGraph(attributePaths = {"callRoom", "callRoom.host", "inviter", "invitee"})
    List<CallInvitation> findByInviteeIdAndStatus(Long inviteeId, CallInvitationStatus status);

    @EntityGraph(attributePaths = {"callRoom", "callRoom.host", "inviter", "invitee"})
    List<CallInvitation> findByStatusAndExpiresAtBefore(CallInvitationStatus status, Instant cutoff);

    List<CallInvitation> findByCallRoomIdAndStatusIn(Long callRoomId, Collection<CallInvitationStatus> statuses);

    boolean existsByCallRoomIdAndInviteeId(Long callRoomId, Long inviteeId);
}
