/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.StockItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockItemRepository extends JpaRepository<StockItem, Long> {

    List<StockItem> findByBrandIdOrderByNameAsc(Long brandId);

    boolean existsByBrandIdAndNameIgnoreCase(Long brandId, String name);

    boolean existsByUnitId(Long unitId);
}
