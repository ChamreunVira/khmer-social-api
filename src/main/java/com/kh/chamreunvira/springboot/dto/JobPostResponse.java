package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.JobType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobPostResponse {

    private Long id;
    private String title;
    private String companyName;
    private String companyLogo;
    private JobType jobType;
    private String location;
    private String salary;
    private String experience;
    private String description;
    private String requirements;
    private String contactEmail;
    private String contactPhone;
    private String contactLink;
    private LocalDate deadline;
    private AuthorResponse author;
    private Instant createdAt;
    private Instant updatedAt;
}
