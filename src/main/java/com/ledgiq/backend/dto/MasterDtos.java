/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.dto;

import com.ledgiq.backend.entity.GstRegType;
import com.ledgiq.backend.entity.LedgerKind;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Companies, account groups, ledgers, units and items. */
public final class MasterDtos {

    private MasterDtos() {
    }

    public record BrandRequest(@NotBlank(message = "Enter a short code") @Size(max = 10) String code,
                               @NotBlank(message = "Enter the company name") @Size(max = 150) String name,
                               @Size(max = 200) String legalName,
                               Boolean active,
                               @Size(max = 500) String address,
                               @NotBlank(message = "Choose the state") @Pattern(regexp = "\\d{2}", message = "State code is two digits") String stateCode,
                               @Pattern(regexp = "^$|\\d{2}[A-Z]{5}\\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]$", message = "GSTIN should look like 32ABCDE1234F1Z5") String gstNumber,
                               @Pattern(regexp = "^$|[A-Z]{5}\\d{4}[A-Z]$", message = "PAN should look like ABCDE1234F") String pan,
                               @Size(max = 20) String contactNumber,
                               @Size(max = 150) String email,
                               @Size(max = 100) String bankName,
                               @Size(max = 30) String bankAccountNumber,
                               @Size(max = 11) String ifscCode,
                               @Size(max = 80) String upiId,
                               @Size(max = 20) String colorPalette,
                               @Pattern(regexp = "^$|#[0-9a-fA-F]{6}", message = "Colours look like #1d1d1d") String docColorDark,
                               @Pattern(regexp = "^$|#[0-9a-fA-F]{6}", message = "Colours look like #c9a13b") String docColorAccent,
                               @Min(1) @Max(12) Integer fyStartMonth,
                               LocalDate booksFrom,
                               Boolean inventoryEnabled,
                               Boolean gstEnabled,
                               Boolean roundOffEnabled,
                               Boolean negativeStockAllowed) {
    }

    public record GroupRequest(@NotBlank(message = "Enter the group name") @Size(max = 100) String name,
                               @NotNull(message = "Choose the group it sits under") Long parentId) {
    }

    public record GroupView(Long id, String name, Long parentId, String parentName, String nature, boolean primaryGroup,
                            boolean systemGroup, String primaryName) {
    }

    public record LedgerRequest(@NotBlank(message = "Enter the ledger name") @Size(max = 150) String name,
                                @Size(max = 60) String alias,
                                @NotNull(message = "Choose the group") Long groupId,
                                LedgerKind kind,
                                BigDecimal openingBalance,
                                GstRegType gstRegType,
                                @Pattern(regexp = "^$|\\d{2}[A-Z]{5}\\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]$", message = "GSTIN should look like 32ABCDE1234F1Z5") String gstin,
                                @Pattern(regexp = "^$|\\d{2}", message = "State code is two digits") String stateCode,
                                @Size(max = 10) String pan,
                                @Size(max = 20) String phone,
                                @Size(max = 150) String email,
                                @Size(max = 500) String address,
                                @Min(0) Integer creditDays,
                                BigDecimal creditLimit,
                                Boolean active) {
    }

    public record LedgerView(Long id, String name, String alias, Long groupId, String groupName, String primaryName,
                             String nature, LedgerKind kind, BigDecimal openingBalance, GstRegType gstRegType,
                             String gstin, String stateCode, String pan, String phone, String email, String address,
                             Integer creditDays, BigDecimal creditLimit, boolean active, boolean systemLedger) {
    }

    public record UnitRequest(@NotBlank(message = "Enter the symbol") @Size(max = 10) String symbol,
                              @NotBlank(message = "Enter the name") @Size(max = 60) String name,
                              @Min(0) @Max(4) int decimals) {
    }

    public record ItemRequest(@NotBlank(message = "Enter the item name") @Size(max = 150) String name,
                              @Size(max = 40) String sku,
                              @Size(max = 10) String hsnSac,
                              @NotNull(message = "Choose the unit") Long unitId,
                              @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal gstRate,
                              @DecimalMin("0") BigDecimal salePrice,
                              @DecimalMin("0") BigDecimal purchasePrice,
                              BigDecimal openingQty,
                              @DecimalMin("0") BigDecimal openingRate,
                              BigDecimal reorderLevel,
                              Boolean service,
                              Boolean active) {
    }

    public record ItemView(Long id, String name, String sku, String hsnSac, Long unitId, String unit, int unitDecimals,
                           BigDecimal gstRate, BigDecimal salePrice, BigDecimal purchasePrice, BigDecimal openingQty,
                           BigDecimal openingRate, BigDecimal reorderLevel, boolean service, boolean active,
                           BigDecimal inStock) {
    }
}
