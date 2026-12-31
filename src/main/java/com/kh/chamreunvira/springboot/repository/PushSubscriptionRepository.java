package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.PushSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    List<PushSubscription> findByUserId(Long userId);

    Optional<PushSubscription> findByEndpoint(String endpoint);

    void deleteByEndpointAndUserId(String endpoint, Long userId);

    void deleteByEndpoint(String endpoint);
}
