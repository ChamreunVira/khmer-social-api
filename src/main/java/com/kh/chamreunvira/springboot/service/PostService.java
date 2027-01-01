package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.CursorPageResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.dto.PostRequest;
import com.kh.chamreunvira.springboot.dto.PostResponse;
import com.kh.chamreunvira.springboot.model.Post;

import java.util.List;

public interface PostService {

    Post create(PostRequest req) throws Exception;

    List<PostResponse> getAll();

    PageResponse<PostResponse> getPage(int page, int size);

    CursorPageResponse<PostResponse> getFeed(Long cursor, int limit, String query);

    PageResponse<PostResponse> getPostsByUserIdPage(Long userId, int page, int size);

    List<PostResponse> getPostsByUserId(Long userId);

    PostResponse getById(Long id);

    Post fetchPostById(Long id);

    Post update(Long id , PostRequest req);

    void delete(Long id);

    void share(Long id);

}
