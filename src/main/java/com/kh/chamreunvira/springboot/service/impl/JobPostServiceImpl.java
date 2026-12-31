package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.AuthorResponse;
import com.kh.chamreunvira.springboot.dto.JobPostRequest;
import com.kh.chamreunvira.springboot.dto.JobPostResponse;
import com.kh.chamreunvira.springboot.dto.PageResponse;
import com.kh.chamreunvira.springboot.enumz.JobType;
import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import com.kh.chamreunvira.springboot.mapper.exception.CustomMessageException;
import com.kh.chamreunvira.springboot.model.JobPost;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.JobPostRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.JobPostService;
import com.kh.chamreunvira.springboot.service.StorageService;
import com.kh.chamreunvira.springboot.utils.UploadValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class JobPostServiceImpl implements JobPostService {

    private final JobPostRepository jobPostRepository;
    private final AuthService authService;
    private final StorageService storageService;
    private final UploadValidator uploadValidator;

    @Override
    @Transactional
    public JobPostResponse create(JobPostRequest request) throws Exception {
        User currentUser = authService.getCurrentUser();
        String logoUrl = uploadLogoIfPresent(request.getCompanyLogoFile());

        JobPost jobPost = JobPost.builder()
                .author(currentUser)
                .title(request.getTitle().trim())
                .companyName(request.getCompanyName().trim())
                .companyLogo(logoUrl)
                .jobType(request.getJobType() != null ? request.getJobType() : JobType.FULL_TIME)
                .location(request.getLocation().trim())
                .salary(trimToNull(request.getSalary()))
                .experience(trimToNull(request.getExperience()))
                .description(request.getDescription().trim())
                .requirements(trimToNull(request.getRequirements()))
                .contactEmail(trimToNull(request.getContactEmail()))
                .contactPhone(trimToNull(request.getContactPhone()))
                .contactLink(trimToNull(request.getContactLink()))
                .deadline(request.getDeadline())
                .build();

        return toResponse(jobPostRepository.save(jobPost));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobPostResponse> getJobs(int page, int size, String query, JobType jobType) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        String normalizedQuery = trimToNull(query);

        Page<JobPost> result = jobPostRepository.searchJobs(
                jobType,
                normalizedQuery,
                PageRequest.of(safePage, safeSize)
        );

        return PageResponse.<JobPostResponse>builder()
                .content(result.getContent().stream().map(this::toResponse).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .hasNext(result.hasNext())
                .hasPrevious(result.hasPrevious())
                .last(result.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public JobPostResponse getById(Long id) {
        JobPost jobPost = jobPostRepository.findById(id)
                .orElseThrow(() -> new CustomMessageException("Job posting not found.", HttpStatus.NOT_FOUND.value()));
        return toResponse(jobPost);
    }

    @Override
    @Transactional
    public JobPostResponse update(Long id, JobPostRequest request) throws Exception {
        User currentUser = authService.getCurrentUser();
        JobPost jobPost = jobPostRepository.findById(id)
                .orElseThrow(() -> new CustomMessageException("Job posting not found.", HttpStatus.NOT_FOUND.value()));

        if (!jobPost.getAuthor().getId().equals(currentUser.getId())) {
            throw new CustomMessageException("You do not have permission to edit this job posting.", HttpStatus.FORBIDDEN.value());
        }

        if (request.getCompanyLogoFile() != null && !request.getCompanyLogoFile().isEmpty()) {
            jobPost.setCompanyLogo(uploadLogoIfPresent(request.getCompanyLogoFile()));
        } else if (Boolean.TRUE.equals(request.getRemoveLogo())) {
            jobPost.setCompanyLogo(null);
        }

        jobPost.setTitle(request.getTitle().trim());
        jobPost.setCompanyName(request.getCompanyName().trim());
        jobPost.setJobType(request.getJobType() != null ? request.getJobType() : jobPost.getJobType());
        jobPost.setLocation(request.getLocation().trim());
        jobPost.setSalary(trimToNull(request.getSalary()));
        jobPost.setExperience(trimToNull(request.getExperience()));
        jobPost.setDescription(request.getDescription().trim());
        jobPost.setRequirements(trimToNull(request.getRequirements()));
        jobPost.setContactEmail(trimToNull(request.getContactEmail()));
        jobPost.setContactPhone(trimToNull(request.getContactPhone()));
        jobPost.setContactLink(trimToNull(request.getContactLink()));
        jobPost.setDeadline(request.getDeadline());

        return toResponse(jobPostRepository.save(jobPost));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        User currentUser = authService.getCurrentUser();
        JobPost jobPost = jobPostRepository.findById(id)
                .orElseThrow(() -> new CustomMessageException("Job posting not found.", HttpStatus.NOT_FOUND.value()));

        if (!jobPost.getAuthor().getId().equals(currentUser.getId())) {
            throw new CustomMessageException("You do not have permission to delete this job posting.", HttpStatus.FORBIDDEN.value());
        }

        jobPostRepository.delete(jobPost);
    }

    private String uploadLogoIfPresent(MultipartFile logoFile) throws Exception {
        if (logoFile == null || logoFile.isEmpty()) {
            return null;
        }
        uploadValidator.validate(logoFile, UploadCategory.COMPANY_LOGO);
        return storageService.upload(logoFile, UploadCategory.COMPANY_LOGO);
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private JobPostResponse toResponse(JobPost jobPost) {
        User author = jobPost.getAuthor();
        AuthorResponse authorResponse = new AuthorResponse(
                author.getId(),
                author.getFullName(),
                author.getNickname(),
                author.getProfile(),
                author.isVerified()
        );

        return JobPostResponse.builder()
                .id(jobPost.getId())
                .title(jobPost.getTitle())
                .companyName(jobPost.getCompanyName())
                .companyLogo(jobPost.getCompanyLogo())
                .jobType(jobPost.getJobType())
                .location(jobPost.getLocation())
                .salary(jobPost.getSalary())
                .experience(jobPost.getExperience())
                .description(jobPost.getDescription())
                .requirements(jobPost.getRequirements())
                .contactEmail(jobPost.getContactEmail())
                .contactPhone(jobPost.getContactPhone())
                .contactLink(jobPost.getContactLink())
                .deadline(jobPost.getDeadline())
                .author(authorResponse)
                .createdAt(jobPost.getCreatedAt())
                .updatedAt(jobPost.getUpdatedAt())
                .build();
    }
}
