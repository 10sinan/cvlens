package com.cvlens.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cvlens.model.Company;

public interface CompanyRepository extends JpaRepository<Company, Long> {

    Optional<Company> findByOwnerEmail(String email);
}
