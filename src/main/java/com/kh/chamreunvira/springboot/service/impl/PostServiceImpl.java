package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.CursorPageResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.dto.PostRequest;
import com.kh.chamreunvira.springboot.dto.PostResponse;
import com.kh.chamreunvira.springboot.enumz.FriendRequestStatus;
import com.kh.chamreunvira.springboot.enumz.PostVisibility;
import com.kh.chamreunvira.springboot.event.PostPublishedEvent;
import com.kh.chamreunvira.springboot.event.PostSharedEvent;
import com.kh.chamreunvira.springboot.mapper.PostMapper;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.Post;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.FriendRequestRepository;
import com.kh.chamreunvira.springboot.repository.PostRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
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
    private final FriendRequestRepository friendRequestRepository;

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
    @Transactional
    public Post update(Long id, PostRequest req) {
        Post existsPost = postRepository.
                findById(id).orElseThrow(() -> new UsernameNotFoundException("User not found with: " + id));
        existsPost.setTitle(req.getTitle());
        existsPost.setContent(req.getContent());
        if (req.getVisibility() != null) {
            existsPost.setVisibility(req.getVisibility());
        }
        return postRepository.save(existsPost);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PostResponse> getAll() {
        User user = authService.getCurrentUser();
        List<Post> posts = postRepository.findAll().stream()
                .filter(post -> canView(post, user.getId()))
                .toList();
        return postMapper.mapperToList(posts, user.getId());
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

        List<Post> visibleRows = rows.stream()
                .filter(post -> canView(post, user.getId()))
                .toList();
        boolean hasMore = visibleRows.size() > safeLimit;
        List<Post> pageRows = hasMore ? visibleRows.subList(0, safeLimit) : visibleRows;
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
        List<Post> visible = posts.getContent().stream()
                .filter(post -> canView(post, currentUserId))
                .toList();
        return PageResponse.<PostResponse>builder()
                .content(postMapper.mapperToList(visible, currentUserId))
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
        List<Post> posts = postRepository.findByUserId(userId).stream()
                .filter(post -> canView(post, currentUser.getId()))
                .toList();
        return postMapper.mapperToList(posts, currentUser.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PostResponse getById(Long id) {
        User user = authService.getCurrentUser();
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with user: " + id));
        if (!canView(post, user.getId())) {
            throw new CustomMessageException("Post not found.", HttpStatus.NOT_FOUND.value());
        }
        return postMapper.mapperToResponse(post , user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Post fetchPostById(Long id) {
        return postRepository.findById(id).orElseThrow(() -> new UsernameNotFoundException("User not found with id: " + id));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Post post = postRepository.findById(id).orElseThrow(() -> new UsernameNotFoundException("User not found with id: " + id));
        postRepository.delete(post);
    }

    @Override
    @Transactional
    public void share(Long id) {
        User user = authService.getCurrentUser();
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with id: " + id));
        if (!canView(post, user.getId())) {
            throw new CustomMessageException("Post not found.", HttpStatus.NOT_FOUND.value());
        }
        Long authorId = post.getUser() != null ? post.getUser().getId() : null;
        if (authorId != null && !authorId.equals(user.getId())) {
            eventPublisher.publishEvent(new PostSharedEvent(post.getId(), user.getId(), authorId));
        }
    }

    private boolean canView(Post post, Long viewerId) {
        if (post == null) {
            return false;
        }
        Long authorId = post.getUser() != null ? post.getUser().getId() : null;
        if (authorId == null || (viewerId != null && authorId.equals(viewerId))) {
            return true;
        }
        PostVisibility visibility = post.getVisibility() == null ? PostVisibility.PUBLIC : post.getVisibility();
        if (visibility == PostVisibility.PUBLIC) {
            return true;
        }
        if (visibility == PostVisibility.PRIVATE) {
            return false;
        }
        return viewerId != null && friendRequestRepository.existsAcceptedFriendship(
                authorId,
                viewerId,
                FriendRequestStatus.ACCEPTED
        );
    }
}
