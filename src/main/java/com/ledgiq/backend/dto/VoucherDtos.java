/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.dto;

import com.ledgiq.backend.entity.DrCr;
import com.ledgiq.backend.entity.VoucherClass;
import com.ledgiq.backend.entity.VoucherStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Vouchers as entered and as shown. */
public final class VoucherDtos {

    private VoucherDtos() {
    }

    /**
     * Item vouchers (sales, purchase, notes): partyLedgerId and item lines (itemId, qty, rate, discountPct).
     * The others: ledger lines (ledgerId, amount, drCr). version: the one opened, when changing a voucher.
     */
    public record VoucherRequest(@NotNull(message = "Choose the entry type") VoucherClass voucherClass,
                                 @NotNull(message = "Enter the date") LocalDate voucherDate,
                                 Long partyLedgerId,
                                 Long accountLedgerId,
                                 String placeOfSupply,
                                 @Size(max = 60) String reference,
                                 @Size(max = 500) String narration,
                                 @NotEmpty(message = "Add at least one line") List<@Valid LineRequest> lines,
                                 Integer version,
                                 @Size(max = 4000, message = "Terms are at most 4000 characters") String terms,
                                 @Size(max = 150, message = "The customer's name is at most 150 characters") String partyName,
                                 @Size(max = 500, message = "The address is at most 500 characters") String partyAddress,
                                 @Pattern(regexp = "^$|\\d{2}[A-Z]{5}\\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]$", message = "GSTIN should look like 32ABCDE1234F1Z5") String partyGstin,
                                 @Size(max = 20, message = "The phone is at most 20 characters") String partyPhone,
                                 @Pattern(regexp = "^$|PCT|AMT", message = "The discount is PCT or AMT") String billDiscountType,
                                 BigDecimal billDiscountValue,
                                 BigDecimal billGstRate,
                                 @Size(max = 4000, message = "The text before the items is at most 4000 characters") String intro) {

        public VoucherRequest(VoucherClass voucherClass, LocalDate voucherDate, Long partyLedgerId, Long accountLedgerId,
                              String placeOfSupply, String reference, String narration, List<LineRequest> lines, Integer version) {
            this(voucherClass, voucherDate, partyLedgerId, accountLedgerId, placeOfSupply, reference, narration, lines, version, null);
        }

        public VoucherRequest(VoucherClass voucherClass, LocalDate voucherDate, Long partyLedgerId, Long accountLedgerId,
                              String placeOfSupply, String reference, String narration, List<LineRequest> lines, Integer version,
                              String terms) {
            this(voucherClass, voucherDate, partyLedgerId, accountLedgerId, placeOfSupply, reference, narration, lines, version, terms,
                    null, null, null, null);
        }

        public VoucherRequest(VoucherClass voucherClass, LocalDate voucherDate, Long partyLedgerId, Long accountLedgerId,
                              String placeOfSupply, String reference, String narration, List<LineRequest> lines, Integer version,
                              String terms, String partyName, String partyAddress, String partyGstin, String partyPhone) {
            this(voucherClass, voucherDate, partyLedgerId, accountLedgerId, placeOfSupply, reference, narration, lines, version, terms,
                    partyName, partyAddress, partyGstin, partyPhone, null, null, null);
        }

        public VoucherRequest(VoucherClass voucherClass, LocalDate voucherDate, Long partyLedgerId, Long accountLedgerId,
                              String placeOfSupply, String reference, String narration, List<LineRequest> lines, Integer version,
                              String terms, String partyName, String partyAddress, String partyGstin, String partyPhone,
                              String billDiscountType, BigDecimal billDiscountValue, BigDecimal billGstRate) {
            this(voucherClass, voucherDate, partyLedgerId, accountLedgerId, placeOfSupply, reference, narration, lines, version, terms,
                    partyName, partyAddress, partyGstin, partyPhone, billDiscountType, billDiscountValue, billGstRate, null);
        }
    }

    /**
     * design: item lines only, a door / window drawing as the web app's Design JSON (printed in the Design style).
     * itemName, hsnSac, unit, gstRate: a quotation line for an item that is not in the masters (itemId empty). On any
     * quotation line, unit is its measure and gstRate its GST (instead of the item's), pieces the number of doors /
     * windows when it is billed by area, and costing its internal costing (JSON).
     */
    public record LineRequest(Long itemId, Long ledgerId, @Size(max = 200) String description, BigDecimal qty,
                              BigDecimal rate, BigDecimal discountPct, BigDecimal amount, DrCr drCr,
                              @Size(max = 20000, message = "The drawing is too large") String design,
                              @Size(max = 150, message = "An item name is at most 150 characters") String itemName,
                              @Size(max = 10, message = "HSN / SAC is at most 10 characters") String hsnSac,
                              @Size(max = 10, message = "A unit is at most 10 characters") String unit,
                              BigDecimal gstRate,
                              BigDecimal pieces,
                              @Size(max = 20000, message = "The costing is too large") String costing) {

        public LineRequest(Long itemId, Long ledgerId, String description, BigDecimal qty, BigDecimal rate,
                           BigDecimal discountPct, BigDecimal amount, DrCr drCr) {
            this(itemId, ledgerId, description, qty, rate, discountPct, amount, drCr, null);
        }

        public LineRequest(Long itemId, Long ledgerId, String description, BigDecimal qty, BigDecimal rate,
                           BigDecimal discountPct, BigDecimal amount, DrCr drCr, String design) {
            this(itemId, ledgerId, description, qty, rate, discountPct, amount, drCr, design, null, null, null, null);
        }

        public LineRequest(Long itemId, Long ledgerId, String description, BigDecimal qty, BigDecimal rate,
                           BigDecimal discountPct, BigDecimal amount, DrCr drCr, String design, String itemName, String hsnSac,
                           String unit, BigDecimal gstRate) {
            this(itemId, ledgerId, description, qty, rate, discountPct, amount, drCr, design, itemName, hsnSac, unit, gstRate, null, null);
        }
    }

    public record LineView(int lineNo, Long itemId, String itemName, String hsnSac, String unit, Long ledgerId,
                           String ledgerName, String description, BigDecimal qty, BigDecimal rate,
                           BigDecimal discountPct, BigDecimal amount, BigDecimal gstRate, BigDecimal cgst,
                           BigDecimal sgst, BigDecimal igst, DrCr drCr, String design, BigDecimal pieces, String costing) {
    }

    public record PostingView(Long ledgerId, String ledgerName, BigDecimal debit, BigDecimal credit) {
    }

    public record VoucherView(Long id, VoucherClass voucherClass, String voucherNumber, LocalDate voucherDate,
                              Long partyLedgerId, String partyName, String partyGstin, String partyAddress, String partyPhone,
                              Long accountLedgerId, String placeOfSupply, boolean interState, String reference,
                              String narration, String terms, String intro, String billDiscountType, BigDecimal billDiscountValue,
                              BigDecimal billDiscount, BigDecimal billGstRate, VoucherStatus status, BigDecimal taxableTotal, BigDecimal cgstTotal,
                              BigDecimal sgstTotal, BigDecimal igstTotal, BigDecimal taxTotal, BigDecimal roundOff,
                              BigDecimal grandTotal, String amountInWords, List<LineView> lines,
                              List<PostingView> postings, String createdBy, LocalDateTime createdAt,
                              LocalDateTime updatedAt, Integer version) {
    }

    public record VoucherSummary(Long id, VoucherClass voucherClass, String voucherNumber, LocalDate voucherDate,
                                 String partyName, String narration, BigDecimal grandTotal, VoucherStatus status) {
    }
}
