package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.enumz.JobType;
import com.kh.chamreunvira.springboot.model.JobPost;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface JobPostRepository extends JpaRepository<JobPost, Long> {

    @EntityGraph(attributePaths = {"author"})
    @Query("""
            SELECT j FROM JobPost j
            WHERE (:jobType IS NULL OR j.jobType = :jobType)
              AND (
                :query IS NULL OR :query = '' OR
                LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR
                LOWER(j.companyName) LIKE LOWER(CONCAT('%', :query, '%')) OR
                LOWER(j.location) LIKE LOWER(CONCAT('%', :query, '%')) OR
                LOWER(j.description) LIKE LOWER(CONCAT('%', :query, '%'))
              )
            ORDER BY j.createdAt DESC, j.id DESC
            """)
    Page<JobPost> searchJobs(
            @Param("jobType") JobType jobType,
            @Param("query") String query,
            Pageable pageable
    );

    @Override
    @EntityGraph(attributePaths = {"author"})
    Optional<JobPost> findById(Long id);
}
