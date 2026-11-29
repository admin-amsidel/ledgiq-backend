/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.Ledger;
import com.ledgiq.backend.entity.LedgerKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LedgerRepository extends JpaRepository<Ledger, Long> {

    List<Ledger> findByBrandIdOrderByNameAsc(Long brandId);

    Optional<Ledger> findFirstByBrandIdAndKindOrderByIdAsc(Long brandId, LedgerKind kind);

    boolean existsByBrandIdAndNameIgnoreCase(Long brandId, String name);

    boolean existsByGroupId(Long groupId);
}
