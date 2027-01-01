package com.kh.chamreunvira.springboot.event;

public record PostLikedEvent(Long postId, Long actorId, Long postAuthorId) {
}
