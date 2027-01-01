package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.enumz.FriendRequestStatus;
import com.kh.chamreunvira.springboot.model.FriendRequest;
import com.kh.chamreunvira.springboot.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FriendRequestRepository extends JpaRepository<FriendRequest , Long> {

    Optional<FriendRequest> findBySenderAndReceiver(User sender , User receiver);

    List<FriendRequest> findBySenderAndStatusOrReceiverAndStatus(
            User sender, FriendRequestStatus statusOne, User receiver, FriendRequestStatus statusTwo
    );

    List<FriendRequest> findByReceiverAndStatus(User receiver, FriendRequestStatus status);

    Optional<FriendRequest> findBySenderAndReceiverAndStatus(User userId , User friend , FriendRequestStatus status);

    @Query("""
            SELECT DISTINCT CASE WHEN fr.sender.id = :userId THEN fr.receiver.id ELSE fr.sender.id END
            FROM FriendRequest fr
            WHERE fr.status = :status
              AND (fr.sender.id = :userId OR fr.receiver.id = :userId)
            """)
    List<Long> findFriendIdsByStatus(
            @Param("userId") Long userId,
            @Param("status") FriendRequestStatus status
    );

    @Query("""
            SELECT CASE WHEN COUNT(fr) > 0 THEN true ELSE false END
            FROM FriendRequest fr
            WHERE fr.status = :status
              AND (
                  (fr.sender.id = :firstUserId AND fr.receiver.id = :secondUserId)
                  OR (fr.sender.id = :secondUserId AND fr.receiver.id = :firstUserId)
              )
            """)
    boolean existsAcceptedFriendship(
            @Param("firstUserId") Long firstUserId,
            @Param("secondUserId") Long secondUserId,
            @Param("status") FriendRequestStatus status
    );

}
