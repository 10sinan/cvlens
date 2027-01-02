package com.cvlens.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cvlens.model.Role;
import com.cvlens.model.RoleName;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(RoleName name);
}
