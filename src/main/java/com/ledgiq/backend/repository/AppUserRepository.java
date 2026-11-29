/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.AppUser;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    @EntityGraph(attributePaths = "brand")
    Optional<AppUser> findByUserIdIgnoreCase(String userId);

    @EntityGraph(attributePaths = "brand")
    Optional<AppUser> findWithBrandById(Long id);

    @EntityGraph(attributePaths = "brand")
    List<AppUser> findAllByOrderByNameAsc();

    boolean existsByUserIdIgnoreCase(String userId);
}
