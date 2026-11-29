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
import java.time.LocalDateTime;

/** An account: a customer, a supplier, a bank, an expense, a tax... Its opening balance is a debit when positive. */
@Entity
@Table(name = "ledgers")
@Getter
@Setter
@NoArgsConstructor
public class Ledger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 60)
    private String alias;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LedgerKind kind = LedgerKind.GENERAL;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal openingBalance = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(length = 15)
    private GstRegType gstRegType;

    @Column(length = 15)
    private String gstin;

    /** The party's state: the place of supply its invoices start with. */
    @Column(length = 2)
    private String stateCode;

    @Column(length = 10)
    private String pan;

    @Column(length = 20)
    private String phone;

    @Column(length = 150)
    private String email;

    @Column(length = 500)
    private String address;

    private Integer creditDays;

    @Column(precision = 18, scale = 2)
    private BigDecimal creditLimit;

    @Column(nullable = false)
    private boolean active = true;

    /** Made with the company (Cash, Sales, the tax ledgers...): cannot be deleted. */
    @Column(nullable = false)
    private boolean systemLedger;

    private LocalDateTime createdAt;

    @PrePersist
    void created() {
        createdAt = LocalDateTime.now();
    }
}
