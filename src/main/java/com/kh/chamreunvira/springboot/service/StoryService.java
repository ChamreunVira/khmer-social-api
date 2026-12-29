package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.StoryRequest;
import com.kh.chamreunvira.springboot.dto.StoryResponse;

import java.util.List;

public interface StoryService {

    StoryResponse create(StoryRequest request) throws Exception;

    List<StoryResponse> getActiveStories();

    void delete(Long id);
}
