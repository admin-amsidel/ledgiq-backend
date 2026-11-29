/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.Posting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface PostingRepository extends JpaRepository<Posting, Long> {

    List<Posting> findByVoucherId(Long voucherId);

    List<Posting> findByVoucherIdIn(java.util.Collection<Long> voucherIds);

    @Modifying(flushAutomatically = true)
    @Query("delete from Posting p where p.voucherId = :voucherId")
    void deleteByVoucherId(@Param("voucherId") Long voucherId);

    boolean existsByLedgerId(Long ledgerId);

    /** [ledgerId, sum] of postings on or before a date. */
    @Query("select p.ledgerId, sum(p.amount) from Posting p where p.brandId = :brand and p.postingDate <= :to group by p.ledgerId")
    List<Object[]> totalsTo(@Param("brand") Long brand, @Param("to") LocalDate to);

    /** [ledgerId, sum] of postings in a period. */
    @Query("""
            select p.ledgerId, sum(p.amount) from Posting p
            where p.brandId = :brand and p.postingDate between :from and :to group by p.ledgerId""")
    List<Object[]> totalsBetween(@Param("brand") Long brand, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [ledgerId, last posting date] up to a date. */
    @Query("select p.ledgerId, max(p.postingDate) from Posting p where p.brandId = :brand and p.postingDate <= :to group by p.ledgerId")
    List<Object[]> lastDates(@Param("brand") Long brand, @Param("to") LocalDate to);

    @Query("""
            select coalesce(sum(p.amount), 0) from Posting p
            where p.brandId = :brand and p.ledgerId = :ledger and p.postingDate < :before""")
    BigDecimal totalBefore(@Param("brand") Long brand, @Param("ledger") Long ledger, @Param("before") LocalDate before);

    @Query("""
            select p from Posting p
            where p.brandId = :brand and p.ledgerId = :ledger and p.postingDate between :from and :to
            order by p.postingDate, p.voucherId, p.id""")
    List<Posting> forLedger(@Param("brand") Long brand, @Param("ledger") Long ledger, @Param("from") LocalDate from,
                            @Param("to") LocalDate to);
}
