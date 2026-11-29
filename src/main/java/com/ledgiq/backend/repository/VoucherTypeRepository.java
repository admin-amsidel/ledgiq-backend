/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.VoucherClass;
import com.ledgiq.backend.entity.VoucherType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface VoucherTypeRepository extends JpaRepository<VoucherType, Long> {

    List<VoucherType> findByBrandIdOrderByIdAsc(Long brandId);

    /** Locked until the voucher is saved, so two people saving at once never get the same number. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<VoucherType> findByBrandIdAndVoucherClass(Long brandId, VoucherClass voucherClass);
}
