package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.CommentRequest;
import com.kh.chamreunvira.springboot.dto.CommentResponse;
import com.kh.chamreunvira.springboot.event.CommentCreatedEvent;
import com.kh.chamreunvira.springboot.mapper.PostMapper;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.Comment;
import com.kh.chamreunvira.springboot.model.Post;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.CommentRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.CommentService;
import com.kh.chamreunvira.springboot.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final PostService postService;
    private final AuthService authService;
    private final PostMapper postMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public Comment create(Long postId , CommentRequest request) {
        // Enforce post visibility before allowing a comment or reply.
        postService.getById(postId);
        Comment comment = new Comment();
        comment.setContent(request.getContent());
        Post post = postService.fetchPostById(postId);
        comment.setPost(post);
        User user = authService.getCurrentUser();
        comment.setUser(user);

        Comment parent = null;
        if (request.getParentCommentId() != null) {
            parent = commentRepository.findById(request.getParentCommentId())
                    .orElseThrow(() -> new CustomMessageException(
                            "Parent comment not found.",
                            HttpStatus.BAD_REQUEST.value()
                    ));
            if (parent.getPost() == null || !parent.getPost().getId().equals(postId)) {
                throw new CustomMessageException(
                        "Parent comment does not belong to this post.",
                        HttpStatus.BAD_REQUEST.value()
                );
            }
            comment.setParentCommentId(parent.getId());
        }

        Comment saved = commentRepository.save(comment);
        eventPublisher.publishEvent(new CommentCreatedEvent(
                saved.getId(),
                postId,
                user.getId(),
                post.getUser() != null ? post.getUser().getId() : null,
                parent != null ? parent.getId() : null,
                parent != null && parent.getUser() != null ? parent.getUser().getId() : null,
                saved.getContent()
        ));
        return saved;
    }

    @Override
    @Transactional
    public Comment update(Long commentId , CommentRequest request) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("Comment not found with Id : " + commentId));
        comment.setContent(request.getContent());
        return commentRepository.save(comment);
    }

    @Override
    @Transactional
    public void delete(Long commentId) {
        Comment comment = commentRepository
                .findById(commentId).orElseThrow(() -> new IllegalArgumentException("Comment not found with id: " + commentId));
        commentRepository.delete(comment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByPostId(Long postId) {
        postService.getById(postId);
        Post post = postService.fetchPostById(postId);
        return postMapper.mapperToResponseFromComment(post.getComments());
    }

}
