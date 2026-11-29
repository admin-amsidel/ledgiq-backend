/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.StockMove;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface StockMoveRepository extends JpaRepository<StockMove, Long> {

    @Modifying(flushAutomatically = true)
    @Query("delete from StockMove m where m.voucherId = :voucherId")
    void deleteByVoucherId(@Param("voucherId") Long voucherId);

    /** Quantity in minus out for one item up to a date (opening stock not included). */
    @Query("select coalesce(sum(m.qtyIn - m.qtyOut), 0) from StockMove m where m.itemId = :item and m.moveDate <= :to")
    java.math.BigDecimal movedTo(@Param("item") Long item, @Param("to") LocalDate to);

    /** [qtyIn, valueIn] of one item's inward moves up to a date: its weighted average cost with the opening stock. */
    @Query("select coalesce(sum(m.qtyIn), 0), coalesce(sum(m.qtyIn * m.rate), 0) from StockMove m where m.itemId = :item and m.moveDate <= :to")
    List<Object[]> inwardTo(@Param("item") Long item, @Param("to") LocalDate to);

    /** [itemId, qtyIn, qtyOut, valueIn] of moves in a period (valueIn = inward quantity x rate). */
    @Query("""
            select m.itemId, sum(m.qtyIn), sum(m.qtyOut), sum(m.qtyIn * m.rate) from StockMove m
            where m.brandId = :brand and m.moveDate between :from and :to group by m.itemId""")
    List<Object[]> totalsBetween(@Param("brand") Long brand, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [itemId, qtyIn, qtyOut, valueIn] of moves before a date. */
    @Query("""
            select m.itemId, sum(m.qtyIn), sum(m.qtyOut), sum(m.qtyIn * m.rate) from StockMove m
            where m.brandId = :brand and m.moveDate < :before group by m.itemId""")
    List<Object[]> totalsBefore(@Param("brand") Long brand, @Param("before") LocalDate before);
}
