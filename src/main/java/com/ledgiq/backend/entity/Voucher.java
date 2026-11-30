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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** One transaction: an invoice, a receipt, a journal... Its postings are made by VoucherService and nowhere else. */
@Entity
@Table(name = "vouchers")
@Getter
@Setter
@NoArgsConstructor
public class Voucher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "voucher_type_id", nullable = false)
    private Long voucherTypeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private VoucherClass voucherClass;

    @Column(nullable = false, length = 30)
    private String voucherNumber;

    @Column(nullable = false)
    private LocalDate voucherDate;

    @Column(name = "party_ledger_id")
    private Long partyLedgerId;

    /** Item vouchers: the sales or purchase account the goods are posted to. */
    @Column(name = "account_ledger_id")
    private Long accountLedgerId;

    /** GST state code of the place of supply: same as the company's = CGST + SGST, else IGST. */
    @Column(length = 2)
    private String placeOfSupply;

    /** The supplier's bill number, a cheque number... */
    @Column(length = 60)
    private String reference;

    @Column(length = 500)
    private String narration;

    /** A quotation to a customer who is not a ledger: their name and details as typed (party_ledger_id is empty). */
    @Column(length = 150)
    private String partyName;

    @Column(length = 500)
    private String partyAddress;

    @Column(length = 15)
    private String partyGstin;

    @Column(length = 20)
    private String partyPhone;

    /** A discount on the total (quotations and sales invoices) as entered: PCT or AMT, and its value. */
    @Column(length = 3)
    private String billDiscountType;

    @Column(precision = 18, scale = 2)
    private BigDecimal billDiscountValue;

    /** The rupees the discount on the total came to (already taken off the lines' taxable values). */
    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal billDiscount = BigDecimal.ZERO;

    /** Quotations: one GST rate for every line; null = each line's own. */
    @Column(precision = 5, scale = 2)
    private BigDecimal billGstRate;

    /** Terms and conditions printed under a quotation or invoice. */
    @Column(length = 4000)
    private String terms;

    /** Text printed before the items on a quotation or invoice (a covering note, the scope of work...). */
    @Column(length = 4000)
    private String intro;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private VoucherStatus status = VoucherStatus.POSTED;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal taxableTotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal taxTotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal roundOff = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal grandTotal = BigDecimal.ZERO;

    @Column(length = 40)
    private String createdBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    private int version;

    @OneToMany(mappedBy = "voucher", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineNo")
    private List<VoucherLine> lines = new ArrayList<>();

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
