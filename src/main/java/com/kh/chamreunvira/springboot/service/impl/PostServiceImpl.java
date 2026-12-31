package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.CursorPageResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.dto.PostRequest;
import com.kh.chamreunvira.springboot.dto.PostResponse;
import com.kh.chamreunvira.springboot.event.PostPublishedEvent;
import com.kh.chamreunvira.springboot.mapper.PostMapper;
import com.kh.chamreunvira.springboot.model.Post;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.PostRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.PostService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final PostMapper postMapper;
    private final AuthService authService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public Post create(PostRequest req) throws Exception {
        User user = authService.getCurrentUser();
        Post post = postMapper.mapperToEntity(req , user.getId());
        Post saved = postRepository.save(post);
        eventPublisher.publishEvent(new PostPublishedEvent(saved.getId(), user.getId()));
        return saved;
    }

    @Override
    public Post update(Long id, PostRequest req) {
        Post existsPost = postRepository.
                findById(id).orElseThrow(() -> new UsernameNotFoundException("User not found with: " + id));
        existsPost.setTitle(req.getTitle());
        existsPost.setContent(req.getContent());
        Post savePost = postRepository.save(existsPost);
        return savePost;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PostResponse> getAll() {
        User user = authService.getCurrentUser();
        List<Post> post = postRepository.findAll();
        return postMapper.mapperToList(post , user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getPage(int page, int size) {
        User user = authService.getCurrentUser();
        Page<Post> posts = postRepository.findAllByOrderByIdDesc(PageRequest.of(page, size));
        return toPageResponse(posts, user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public CursorPageResponse<PostResponse> getFeed(Long cursor, int limit, String query) {
        User user = authService.getCurrentUser();
        int safeLimit = Math.max(1, Math.min(limit, 50));
        Long safeCursor = cursor != null && cursor > 0 ? cursor : null;
        String normalizedQuery = query == null || query.isBlank() ? null : query.trim();
        PageRequest pageable = PageRequest.of(0, safeLimit + 1);

        List<Post> rows;
        if (normalizedQuery == null) {
            rows = safeCursor == null
                    ? postRepository.findLatest(pageable)
                    : postRepository.findByIdLessThanOrderByIdDesc(safeCursor, pageable);
        } else {
            rows = safeCursor == null
                    ? postRepository.findByTitleContainingIgnoreCaseOrContentContainingIgnoreCaseOrderByIdDesc(
                            normalizedQuery, normalizedQuery, pageable)
                    : postRepository.searchFeed(safeCursor, normalizedQuery, pageable);
        }

        boolean hasMore = rows.size() > safeLimit;
        List<Post> pageRows = hasMore ? rows.subList(0, safeLimit) : rows;
        Long nextCursor = hasMore && !pageRows.isEmpty() ? pageRows.getLast().getId() : null;

        return CursorPageResponse.<PostResponse>builder()
                .content(postMapper.mapperToList(pageRows, user.getId()))
                .nextCursor(nextCursor)
                .hasMore(hasMore)
                .size(pageRows.size())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getPostsByUserIdPage(Long userId, int page, int size) {
        User currentUser = authService.getCurrentUser();
        Page<Post> posts = postRepository.findByUserIdOrderByIdDesc(userId, PageRequest.of(page, size));
        return toPageResponse(posts, currentUser.getId());
    }

    private PageResponse<PostResponse> toPageResponse(Page<Post> posts, Long currentUserId) {
        return PageResponse.<PostResponse>builder()
                .content(postMapper.mapperToList(posts.getContent(), currentUserId))
                .page(posts.getNumber())
                .size(posts.getSize())
                .totalElements(posts.getTotalElements())
                .totalPages(posts.getTotalPages())
                .hasNext(posts.hasNext())
                .hasPrevious(posts.hasPrevious())
                .last(posts.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PostResponse> getPostsByUserId(Long userId) {
        User currentUser = authService.getCurrentUser();
        List<Post> posts = postRepository.findByUserId(userId);
        return postMapper.mapperToList(posts, currentUser.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PostResponse getById(Long id) {
        User user = authService.getCurrentUser();
        Post post = postRepository.findById(id).orElseThrow(() -> new UsernameNotFoundException("User not found with user: " + id));
        return postMapper.mapperToResponse(post , user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Post fetchPostById(Long id) {
        return postRepository.findById(id).orElseThrow(() -> new UsernameNotFoundException("User not found with id: " + id));
    }

    @Override
    public void delete(Long id) {
        Post post = postRepository.findById(id).orElseThrow(() -> new UsernameNotFoundException("User not found with user: " + id));
        postRepository.delete(post);
    }
}
