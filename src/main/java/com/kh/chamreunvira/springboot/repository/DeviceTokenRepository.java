package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.DeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

    Optional<DeviceToken> findByToken(String token);

    List<DeviceToken> findByUserIdAndActiveTrue(Long userId);

    List<DeviceToken> findByUserIdInAndActiveTrue(Collection<Long> userIds);

    void deleteByTokenAndUserId(String token, Long userId);

    @Modifying
    @Query("UPDATE DeviceToken d SET d.active = false, d.updatedAt = :now WHERE d.token IN :tokens")
    int deactivateByTokenIn(@Param("tokens") Collection<String> tokens, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE DeviceToken d SET d.lastUsedAt = :now, d.updatedAt = :now WHERE d.token IN :tokens")
    int touchLastUsedByTokenIn(@Param("tokens") Collection<String> tokens, @Param("now") Instant now);
}
