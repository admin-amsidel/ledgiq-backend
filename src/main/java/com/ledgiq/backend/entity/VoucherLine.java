/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * A line as entered: on item vouchers an item with quantity, rate, discount and its GST; on the others a ledger with
 * an amount on the debit or credit side.
 */
@Entity
@Table(name = "voucher_lines")
@Getter
@Setter
@NoArgsConstructor
public class VoucherLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voucher_id", nullable = false)
    private Voucher voucher;

    @Column(nullable = false)
    private int lineNo;

    @Column(name = "item_id")
    private Long itemId;

    @Column(name = "ledger_id")
    private Long ledgerId;

    @Column(length = 200)
    private String description;

    @Column(precision = 18, scale = 3)
    private BigDecimal qty;

    @Column(precision = 18, scale = 2)
    private BigDecimal rate;

    @Column(precision = 5, scale = 2)
    private BigDecimal discountPct;

    /** Item lines: the taxable value after discount. Ledger lines: the amount. */
    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal gstRate = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal cgst = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal sgst = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal igst = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(length = 2)
    private DrCr drCr;

    /** A quotation line for an item that is not in the masters: its name, HSN / SAC and unit as typed (item_id is empty). */
    @Column(length = 150)
    private String itemName;

    @Column(length = 10)
    private String hsnSac;

    /** Typed lines: the unit as typed. Quotation lines: their own measure (Sqft, Rft, Box...) instead of the item's unit. */
    @Column(length = 10)
    private String unit;

    /** Quotation lines billed by area: how many doors / windows (qty is then the area). */
    @Column(precision = 18, scale = 3)
    private BigDecimal pieces;

    /** The internal costing of a drawn door or window, as JSON; never printed. */
    @Column(columnDefinition = "text")
    private String costing;

    /** Item lines: a door / window drawing, the web app's Design as JSON; printed in the Design style. */
    @Column(columnDefinition = "text")
    private String design;
}
