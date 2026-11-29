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

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A company (brand) keeping its books in Ledgiq. One Ledgiq install serves many brands; every master and voucher
 * belongs to one. Its state code decides CGST + SGST (same state) or IGST (another state) on its invoices.
 */
@Entity
@Table(name = "brands")
@Getter
@Setter
@NoArgsConstructor
public class Brand {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Short code shown beside the user's name, e.g. HQ. */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 200)
    private String legalName;

    @Column(nullable = false)
    private boolean active = true;

    @Column(length = 500)
    private String address;

    /** Two-digit GST state code, e.g. 32 (Kerala), 29 (Karnataka). */
    @Column(nullable = false, length = 2)
    private String stateCode;

    @Column(length = 15)
    private String gstNumber;

    @Column(length = 10)
    private String pan;

    @Column(length = 20)
    private String contactNumber;

    @Column(length = 150)
    private String email;

    @Column(length = 100)
    private String bankName;

    @Column(length = 30)
    private String bankAccountNumber;

    @Column(length = 11)
    private String ifscCode;

    @Column(length = 80)
    private String upiId;

    /** The colour set its people see Ledgiq in (brand-palette.ts); null = the standard violet. */
    @Column(length = 20)
    private String colorPalette;

    /** Printed invoices and quotations (Table and Design styles): dark and accent colours, #rrggbb; null = black and gold. */
    @Column(length = 7)
    private String docColorDark;

    @Column(length = 7)
    private String docColorAccent;

    /** Month the financial year starts in, 1-12 (4 = April). */
    @Column(nullable = false)
    private int fyStartMonth = 4;

    private LocalDate booksFrom;

    @Column(nullable = false)
    private boolean inventoryEnabled = true;

    @Column(nullable = false)
    private boolean gstEnabled = true;

    /** Invoices are rounded to the nearest rupee, the difference posted to Round Off. */
    @Column(nullable = false)
    private boolean roundOffEnabled = true;

    @Column(nullable = false)
    private boolean negativeStockAllowed = false;

    /** The logo printed on invoices and quotations: a data URL (PNG / JPEG / WebP). Served by GET /api/brands/{id}/logo. */
    @JsonIgnore
    @Column(columnDefinition = "text")
    private String logo;

    /** When the logo last changed; null = no logo. The web app reloads the logo when it changes. */
    private LocalDateTime logoUpdatedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    void created() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void updated() {
        updatedAt = LocalDateTime.now();
    }
}
