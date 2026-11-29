/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.VoucherLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface VoucherLineRepository extends JpaRepository<VoucherLine, Long> {

    boolean existsByItemId(Long itemId);

    boolean existsByLedgerId(Long ledgerId);

    /** GST by voucher class: [class, taxable, cgst, sgst, igst] of posted item vouchers in the period. */
    @Query("""
            select v.voucherClass, sum(l.amount), sum(l.cgst), sum(l.sgst), sum(l.igst)
            from VoucherLine l join l.voucher v
            where v.brandId = :brand and v.status = com.ledgiq.backend.entity.VoucherStatus.POSTED
              and v.voucherDate between :from and :to and l.itemId is not null
            group by v.voucherClass""")
    List<Object[]> gstByClass(@Param("brand") Long brand, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** HSN summary: [class, itemId, gstRate, qty, taxable, cgst, sgst, igst]. */
    @Query("""
            select v.voucherClass, l.itemId, l.gstRate, sum(l.qty), sum(l.amount), sum(l.cgst), sum(l.sgst), sum(l.igst)
            from VoucherLine l join l.voucher v
            where v.brandId = :brand and v.status = com.ledgiq.backend.entity.VoucherStatus.POSTED
              and v.voucherDate between :from and :to and l.itemId is not null
            group by v.voucherClass, l.itemId, l.gstRate""")
    List<Object[]> hsnRows(@Param("brand") Long brand, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Best sellers: [itemId, qty, taxable] of posted sales in the period, highest value first. */
    @Query("""
            select l.itemId, sum(l.qty), sum(l.amount)
            from VoucherLine l join l.voucher v
            where v.brandId = :brand and v.status = com.ledgiq.backend.entity.VoucherStatus.POSTED
              and v.voucherClass = com.ledgiq.backend.entity.VoucherClass.SALES
              and v.voucherDate between :from and :to and l.itemId is not null
            group by l.itemId order by sum(l.amount) desc""")
    List<Object[]> topSold(@Param("brand") Long brand, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
