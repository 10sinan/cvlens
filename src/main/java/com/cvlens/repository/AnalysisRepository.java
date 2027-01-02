package com.cvlens.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cvlens.model.AnalysisRecord;

public interface AnalysisRepository extends JpaRepository<AnalysisRecord, Long> {

    /** En yeni analiz en üstte olacak şekilde bir kullanıcının geçmişi. */
    List<AnalysisRecord> findAllByCreatedByOrderByCreatedAtDescIdDesc(String createdBy);
}
