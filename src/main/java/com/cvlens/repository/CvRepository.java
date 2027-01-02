package com.cvlens.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cvlens.model.Cv;

public interface CvRepository extends JpaRepository<Cv, Long> {

    List<Cv> findAllByOwnerEmailOrderByIdDesc(String email);

    Optional<Cv> findByIdAndOwnerEmail(Long id, String email);
}
