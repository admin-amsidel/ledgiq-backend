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

/** Goods in or out of stock through a voucher, at the voucher's rate. Made by VoucherService only. */
@Entity
@Table(name = "stock_moves")
@Getter
@Setter
@NoArgsConstructor
public class StockMove {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "voucher_id", nullable = false)
    private Long voucherId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(nullable = false)
    private LocalDate moveDate;

    @Column(nullable = false, precision = 18, scale = 3)
    private BigDecimal qtyIn = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 3)
    private BigDecimal qtyOut = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal rate = BigDecimal.ZERO;
}
