package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.enumz.CallRoomStatus;
import com.kh.chamreunvira.springboot.enumz.CallRoomType;
import com.kh.chamreunvira.springboot.model.CallRoom;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CallRoomRepository extends JpaRepository<CallRoom, Long> {

    @EntityGraph(attributePaths = {"host"})
    Optional<CallRoom> findByRoomName(String roomName);

    @Query("SELECT r FROM CallRoom r JOIN FETCH r.host WHERE r.id = :id")
    Optional<CallRoom> findWithHostById(@Param("id") Long id);

    List<CallRoom> findByStatus(CallRoomStatus status);

    List<CallRoom> findByStatusAndCreatedAtBefore(CallRoomStatus status, Instant cutoff);

    List<CallRoom> findByStatusAndTypeAndCreatedAtBefore(
            CallRoomStatus status,
            CallRoomType type,
            Instant cutoff
    );
}
