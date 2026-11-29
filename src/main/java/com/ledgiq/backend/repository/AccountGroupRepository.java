/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.AccountGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountGroupRepository extends JpaRepository<AccountGroup, Long> {

    List<AccountGroup> findByBrandIdOrderBySortOrderAscNameAsc(Long brandId);

    Optional<AccountGroup> findByBrandIdAndNameIgnoreCase(Long brandId, String name);

    boolean existsByParentId(Long parentId);

    long countByBrandId(Long brandId);
}
