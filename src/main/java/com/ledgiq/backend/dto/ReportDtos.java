/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.dto;

import com.ledgiq.backend.entity.VoucherClass;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** What the reports return. Debit amounts are positive; each report states its own signs. */
public final class ReportDtos {

    private ReportDtos() {
    }

    /** A ledger's closing balance on the trial balance: debit or credit, never both. ledgerId null = the items' opening stock. */
    public record TbRow(Long ledgerId, String ledgerName, Long groupId, String groupName, String primaryName,
                        String nature, BigDecimal debit, BigDecimal credit) {
    }

    /** difference = total debit - total credit: non-zero only when opening balances do not agree. */
    public record TrialBalance(LocalDate asOf, List<TbRow> rows, BigDecimal totalDebit, BigDecimal totalCredit,
                               BigDecimal difference) {
    }

    public record AmountLine(Long ledgerId, String name, BigDecimal amount) {
    }

    /** A primary group with its total and the ledgers in it (sub-groups included). */
    public record Section(String name, BigDecimal total, List<AmountLine> lines) {
    }

    /**
     * Trading part: opening stock + purchases + direct expenses on one side, sales + direct incomes + closing stock on
     * the other; gross profit is their difference. Then indirect incomes and expenses to the net profit (negative = loss).
     */
    public record ProfitLoss(LocalDate from, LocalDate to, BigDecimal openingStock, BigDecimal closingStock,
                             List<Section> tradingDebit, List<Section> tradingCredit, BigDecimal grossProfit,
                             List<Section> indirectExpenses, List<Section> indirectIncomes, BigDecimal netProfit,
                             BigDecimal totalIncome, BigDecimal totalExpense) {
    }

    /** Both sides as positive amounts; difference = a mismatch in opening balances (shown on the short side). */
    public record BalanceSheet(LocalDate asOf, List<Section> liabilities, List<Section> assets, BigDecimal profit,
                               BigDecimal closingStock, BigDecimal totalLiabilities, BigDecimal totalAssets,
                               BigDecimal openingDifference) {
    }

    public record StatementRow(LocalDate date, Long voucherId, VoucherClass voucherClass, String voucherNumber,
                               String particulars, String narration, BigDecimal debit, BigDecimal credit,
                               BigDecimal balance) {
    }

    /** Balances: debit positive, credit negative. */
    public record LedgerStatement(Long ledgerId, String ledgerName, String groupName, LocalDate from, LocalDate to,
                                  BigDecimal opening, List<StatementRow> rows, BigDecimal totalDebit,
                                  BigDecimal totalCredit, BigDecimal closing) {
    }

    public record StockRow(Long itemId, String name, String unit, BigDecimal openingQty, BigDecimal openingValue,
                           BigDecimal inQty, BigDecimal inValue, BigDecimal outQty, BigDecimal closingQty,
                           BigDecimal rate, BigDecimal closingValue, boolean belowReorder) {
    }

    public record StockSummary(LocalDate from, LocalDate to, List<StockRow> rows, BigDecimal openingValue,
                               BigDecimal closingValue) {
    }

    public record PartyBalance(Long ledgerId, String name, String phone, String email, String gstin, BigDecimal balance,
                               Integer creditDays, LocalDate lastEntry, BigDecimal creditLimit, boolean overLimit) {
    }

    /** Receivables: customers' debit balances; payables: suppliers' credit balances (both positive). */
    public record Outstanding(LocalDate asOf, List<PartyBalance> receivables, BigDecimal totalReceivable,
                              List<PartyBalance> payables, BigDecimal totalPayable) {
    }

    public record GstHead(BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal total) {
    }

    public record HsnRow(String hsnSac, String description, String unit, BigDecimal gstRate, BigDecimal qty,
                         BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst) {
    }

    /** outward = sales - credit notes; inward = purchases - debit notes; payable = output - input (negative = credit carried). */
    public record GstSummary(LocalDate from, LocalDate to, GstHead outward, GstHead inward, GstHead payable,
                             List<HsnRow> hsn) {
    }

    public record MonthAmount(String month, BigDecimal sales, BigDecimal purchases) {
    }

    public record TopItem(Long itemId, String name, BigDecimal qty, BigDecimal value) {
    }

    public record Dashboard(LocalDate fyFrom, LocalDate today, BigDecimal salesThisYear, BigDecimal purchasesThisYear,
                            BigDecimal salesThisMonth, BigDecimal receivables, BigDecimal payables, BigDecimal cashInHand,
                            BigDecimal bankBalance, BigDecimal stockValue, BigDecimal gstPayableThisMonth,
                            BigDecimal netProfitThisYear, List<MonthAmount> trend, List<TopItem> topItems,
                            List<VoucherDtos.VoucherSummary> recent, int lowStockItems) {
    }
}
