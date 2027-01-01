package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User , Long> {

    Optional<User> findByEmail(String email);
    Optional<User> findByNickname(String nickname);
    boolean existsByEmail(String email);

    @Query("""
            SELECT u FROM User u
            WHERE lower(replace(coalesce(u.nickname, ''), '@', '')) IN :names
            """)
    List<User> findByNormalizedNicknames(@Param("names") Collection<String> names);

}
