package com.kh.chamreunvira.springboot.controller;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import com.kh.chamreunvira.springboot.dto.CursorPageResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.dto.PostRequest;
import com.kh.chamreunvira.springboot.dto.PostResponse;
import com.kh.chamreunvira.springboot.model.Post;
import com.kh.chamreunvira.springboot.service.PostService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE , produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<Post>> createPost(@ModelAttribute PostRequest request) throws Exception {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Create post successfully." , postService.create(request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PostResponse>> getOnePost(@PathVariable Long id) {
        return ResponseEntity.ok().body(ApiResponse.success("Post is found." , postService.getById(id)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<PostResponse>>> getAllPost() {
        return ResponseEntity.ok().body(ApiResponse.success("All post list." , postService.getAll()));
    }

    @GetMapping("/page")
    public ResponseEntity<ApiResponse<PageResponse<PostResponse>>> getPostPage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        return ResponseEntity.ok().body(ApiResponse.success("Post page retrieved successfully.", postService.getPage(safePage, safeSize)));
    }

    @GetMapping("/feed")
    public ResponseEntity<ApiResponse<CursorPageResponse<PostResponse>>> getFeed(
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(required = false) String q) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return ResponseEntity.ok().body(ApiResponse.success(
                "Post feed retrieved successfully.", postService.getFeed(cursor, safeLimit, q)));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<PostResponse>>> getPostsByUserId(@PathVariable Long userId) {
        return ResponseEntity.ok().body(ApiResponse.success("User posts retrieved successfully.", postService.getPostsByUserId(userId)));
    }

    @GetMapping("/user/{userId}/page")
    public ResponseEntity<ApiResponse<PageResponse<PostResponse>>> getPostsByUserIdPage(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        return ResponseEntity.ok().body(ApiResponse.success("User post page retrieved successfully.", postService.getPostsByUserIdPage(userId, safePage, safeSize)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<Post>> updatePost(@PathVariable Long id , @RequestBody PostRequest request) {
        return ResponseEntity.ok().body(ApiResponse.success("Update post successfully." , postService.update(id , request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePost(@PathVariable Long id) {
        postService.delete(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/share")
    public ResponseEntity<ApiResponse<Void>> sharePost(@PathVariable Long id) {
        postService.share(id);
        return ResponseEntity.ok().body(ApiResponse.success("Post shared successfully."));
    }

}
