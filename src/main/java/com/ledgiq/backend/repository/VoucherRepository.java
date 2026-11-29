/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.Voucher;
import com.ledgiq.backend.entity.VoucherClass;
import com.ledgiq.backend.entity.VoucherStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {

    List<Voucher> findByBrandIdAndVoucherDateBetweenOrderByVoucherDateAscIdAsc(Long brandId, LocalDate from, LocalDate to);

    List<Voucher> findByBrandIdAndVoucherClassAndVoucherDateBetweenOrderByVoucherDateAscIdAsc(
            Long brandId, VoucherClass voucherClass, LocalDate from, LocalDate to);

    List<Voucher> findByBrandIdAndVoucherClassInAndStatusAndVoucherDateBetween(
            Long brandId, List<VoucherClass> classes, VoucherStatus status, LocalDate from, LocalDate to);

    boolean existsByPartyLedgerId(Long ledgerId);
}
