package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.PushSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    List<PushSubscription> findByUserId(Long userId);

    List<PushSubscription> findByUserIdIn(Collection<Long> userIds);

    Optional<PushSubscription> findByEndpoint(String endpoint);

    void deleteByEndpointAndUserId(String endpoint, Long userId);

    void deleteByEndpoint(String endpoint);

    void deleteByEndpointIn(Collection<String> endpoints);

    @Modifying
    @Query("DELETE FROM PushSubscription s WHERE s.updatedAt < :cutoff OR (s.updatedAt IS NULL AND s.createdAt < :cutoff)")
    int deleteByUpdatedAtBefore(@Param("cutoff") Instant cutoff);
}
