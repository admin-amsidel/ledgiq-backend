/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A group in a company's chart of accounts (Capital Account, Sundry Debtors, Sales Accounts...). The primary groups are
 * made with the company and cannot be deleted; sub-groups take their parent's nature.
 */
@Entity
@Table(name = "account_groups")
@Getter
@Setter
@NoArgsConstructor
public class AccountGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "parent_id")
    private Long parentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private GroupNature nature;

    @Column(nullable = false)
    private boolean primaryGroup;

    /** Trading items (purchases, direct expenses, sales, direct income): above the gross profit line. */
    @Column(nullable = false)
    private boolean affectsGrossProfit;

    @Column(nullable = false)
    private boolean systemGroup;

    @Column(nullable = false)
    private int sortOrder;
}
