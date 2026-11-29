/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** One change to a master or voucher: who, when, what. Only ever added (the edit log auditors read). */
@Entity
@Table(name = "audit_log")
@Getter
@Setter
@NoArgsConstructor
public class AuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id")
    private Long brandId;

    @Column(length = 40)
    private String userId;

    @Column(nullable = false, length = 30)
    private String entity;

    private Long entityId;

    @Column(nullable = false, length = 20)
    private String action;

    @Column(length = 2000)
    private String detail;

    @Column(nullable = false)
    private Instant at;
}
