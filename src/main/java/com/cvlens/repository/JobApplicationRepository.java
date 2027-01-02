package com.cvlens.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cvlens.model.JobApplication;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    List<JobApplication> findAllByCandidateEmailOrderByIdDesc(String email);

    List<JobApplication> findAllByPostingIdOrderByMatchScoreDescIdAsc(Long postingId);

    Optional<JobApplication> findByIdAndPostingCompanyOwnerEmail(Long id, String email);

    boolean existsByPostingIdAndCandidateEmail(Long postingId, String email);

    boolean existsByCvId(Long cvId);
}
