/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One side of the double entry: a debit (positive) or credit (negative) to a ledger. Every report reads these. */
@Entity
@Table(name = "postings")
@Getter
@Setter
@NoArgsConstructor
public class Posting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "voucher_id", nullable = false)
    private Long voucherId;

    @Column(name = "ledger_id", nullable = false)
    private Long ledgerId;

    @Column(nullable = false)
    private LocalDate postingDate;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    public Posting(Long brandId, Long voucherId, Long ledgerId, LocalDate postingDate, BigDecimal amount) {
        this.brandId = brandId;
        this.voucherId = voucherId;
        this.ledgerId = ledgerId;
        this.postingDate = postingDate;
        this.amount = amount;
    }
}
