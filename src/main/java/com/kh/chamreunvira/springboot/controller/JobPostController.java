package com.kh.chamreunvira.springboot.controller;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import com.kh.chamreunvira.springboot.dto.JobPostRequest;
import com.kh.chamreunvira.springboot.dto.JobPostResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.enumz.JobType;
import com.kh.chamreunvira.springboot.service.JobPostService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/jobs")
@RequiredArgsConstructor
public class JobPostController {

    private final JobPostService jobPostService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<JobPostResponse>> createJob(
            @Valid @ModelAttribute JobPostRequest request
    ) throws Exception {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Job posting created successfully.",
                jobPostService.create(request)
        ));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<JobPostResponse>>> getJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) JobType jobType
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Job postings retrieved successfully.",
                jobPostService.getJobs(page, size, q, jobType)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobPostResponse>> getJobById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Job posting retrieved successfully.",
                jobPostService.getById(id)
        ));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<JobPostResponse>> updateJob(
            @PathVariable Long id,
            @Valid @ModelAttribute JobPostRequest request
    ) throws Exception {
        return ResponseEntity.ok(ApiResponse.success(
                "Job posting updated successfully.",
                jobPostService.update(id, request)
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteJob(@PathVariable Long id) {
        jobPostService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Job posting deleted successfully."));
    }
}
