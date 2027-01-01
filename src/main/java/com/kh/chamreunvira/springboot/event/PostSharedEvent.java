package com.kh.chamreunvira.springboot.event;

public record PostSharedEvent(Long postId, Long actorId, Long postAuthorId) {
}
