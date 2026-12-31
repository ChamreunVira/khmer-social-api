package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.JobPostRequest;
import com.kh.chamreunvira.springboot.dto.JobPostResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.enumz.JobType;

public interface JobPostService {

    JobPostResponse create(JobPostRequest request) throws Exception;

    PageResponse<JobPostResponse> getJobs(int page, int size, String query, JobType jobType);

    JobPostResponse getById(Long id);

    JobPostResponse update(Long id, JobPostRequest request) throws Exception;

    void delete(Long id);
}
