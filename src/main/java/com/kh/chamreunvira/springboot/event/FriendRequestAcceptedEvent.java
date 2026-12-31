package com.kh.chamreunvira.springboot.event;

public record FriendRequestAcceptedEvent(Long requestId, Long senderId, Long accepterId) {
}
