package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.CallHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CallHistoryRepository extends JpaRepository<CallHistory, Long> {

    @EntityGraph(attributePaths = {"callRoom", "callRoom.host", "user"})
    Page<CallHistory> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    boolean existsByCallRoomIdAndUserId(Long callRoomId, Long userId);

    List<CallHistory> findByCallRoomId(Long callRoomId);
}
