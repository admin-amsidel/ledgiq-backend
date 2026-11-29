/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A company's numbering for one voucher class: prefix + next number, e.g. SAL/ 42 gives SAL/42. */
@Entity
@Table(name = "voucher_types")
@Getter
@Setter
@NoArgsConstructor
public class VoucherType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private VoucherClass voucherClass;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(length = 10)
    private String prefix;

    @Column(nullable = false)
    private int nextNumber = 1;
}
