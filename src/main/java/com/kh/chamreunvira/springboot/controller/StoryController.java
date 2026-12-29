package com.kh.chamreunvira.springboot.controller;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import com.kh.chamreunvira.springboot.dto.StoryRequest;
import com.kh.chamreunvira.springboot.dto.StoryResponse;
import com.kh.chamreunvira.springboot.service.StoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/stories")
@RequiredArgsConstructor
public class StoryController {

    private final StoryService storyService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<StoryResponse>>> getActiveStories() {
        return ResponseEntity.ok(ApiResponse.success("Active stories.", storyService.getActiveStories()));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<StoryResponse>> createStory(@ModelAttribute StoryRequest request) throws Exception {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Story created successfully.", storyService.create(request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStory(@PathVariable Long id) {
        storyService.delete(id);
        return ResponseEntity.ok().build();
    }
}
