package com.kh.chamreunvira.springboot.event;

public record CommentCreatedEvent(
        Long commentId,
        Long postId,
        Long actorId,
        Long postAuthorId,
        Long parentCommentId,
        Long parentCommentAuthorId,
        String content
) {
}
