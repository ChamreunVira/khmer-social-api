package com.kh.chamreunvira.springboot.event;

public record FriendRequestSentEvent(Long requestId, Long senderId, Long receiverId) {
}
