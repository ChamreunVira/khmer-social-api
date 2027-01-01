package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.enumz.CallParticipantStatus;
import com.kh.chamreunvira.springboot.model.CallParticipant;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CallParticipantRepository extends JpaRepository<CallParticipant, Long> {

    @EntityGraph(attributePaths = {"user", "callRoom"})
    List<CallParticipant> findByCallRoomId(Long callRoomId);

    @EntityGraph(attributePaths = {"user", "callRoom"})
    Optional<CallParticipant> findByCallRoomIdAndUserId(Long callRoomId, Long userId);

    @EntityGraph(attributePaths = {"user", "callRoom"})
    List<CallParticipant> findByCallRoomIdAndStatusIn(
            Long callRoomId,
            Collection<CallParticipantStatus> statuses
    );

    List<CallParticipant> findByCallRoomIdAndStatus(Long callRoomId, CallParticipantStatus status);

    long countByCallRoomIdAndStatusIn(Long callRoomId, Collection<CallParticipantStatus> statuses);

    @Query("""
            SELECT p FROM CallParticipant p
            JOIN FETCH p.user
            WHERE p.callRoom.id = :callRoomId
              AND p.user.id <> :userId
            """)
    List<CallParticipant> findByCallRoomIdAndUserIdNot(
            @Param("callRoomId") Long callRoomId,
            @Param("userId") Long userId
    );
}
