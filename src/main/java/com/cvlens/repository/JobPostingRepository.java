package com.cvlens.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cvlens.model.JobPosting;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

    List<JobPosting> findAllByOpenTrueOrderByIdDesc();

    List<JobPosting> findAllByCompanyOwnerEmailOrderByIdDesc(String email);

    Optional<JobPosting> findByIdAndCompanyOwnerEmail(Long id, String email);
}
