package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.JobType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class JobPostRequest {

    @NotBlank(message = "Job title is required")
    @Size(max = 150, message = "Job title must be 150 characters or fewer")
    private String title;

    @NotBlank(message = "Company name is required")
    @Size(max = 120, message = "Company name must be 120 characters or fewer")
    private String companyName;

    private JobType jobType = JobType.FULL_TIME;

    @NotBlank(message = "Location is required")
    @Size(max = 150, message = "Location must be 150 characters or fewer")
    private String location;

    @Size(max = 100, message = "Salary must be 100 characters or fewer")
    private String salary;

    @Size(max = 100, message = "Experience must be 100 characters or fewer")
    private String experience;

    @NotBlank(message = "Job description is required")
    @Size(max = 4000, message = "Job description must be 4000 characters or fewer")
    private String description;

    @Size(max = 3000, message = "Requirements must be 3000 characters or fewer")
    private String requirements;

    @Size(max = 120, message = "Contact email must be 120 characters or fewer")
    private String contactEmail;

    @Size(max = 50, message = "Contact phone must be 50 characters or fewer")
    private String contactPhone;

    @Size(max = 300, message = "Contact link must be 300 characters or fewer")
    private String contactLink;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate deadline;

    private MultipartFile companyLogoFile;

    private Boolean removeLogo;
}
