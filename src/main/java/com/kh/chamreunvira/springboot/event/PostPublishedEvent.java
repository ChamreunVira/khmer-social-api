package com.kh.chamreunvira.springboot.event;

public record PostPublishedEvent(Long postId, Long authorId) {
}
