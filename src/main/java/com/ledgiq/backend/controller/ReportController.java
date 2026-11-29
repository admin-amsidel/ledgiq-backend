/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.controller;

import com.ledgiq.backend.dto.ReportDtos.BalanceSheet;
import com.ledgiq.backend.dto.ReportDtos.Dashboard;
import com.ledgiq.backend.dto.ReportDtos.GstSummary;
import com.ledgiq.backend.dto.ReportDtos.LedgerStatement;
import com.ledgiq.backend.dto.ReportDtos.Outstanding;
import com.ledgiq.backend.dto.ReportDtos.ProfitLoss;
import com.ledgiq.backend.dto.ReportDtos.StockSummary;
import com.ledgiq.backend.dto.ReportDtos.TrialBalance;
import com.ledgiq.backend.exception.ApiException;
import com.ledgiq.backend.security.AuthUser;
import com.ledgiq.backend.security.Checkpoint;
import com.ledgiq.backend.security.Menus;
import com.ledgiq.backend.service.BrandScope;
import com.ledgiq.backend.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** The reports of the company in X-Brand-Id; dates are ISO (2026-04-01). */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reports;
    private final BrandScope scope;

    @GetMapping("/dashboard")
    @Checkpoint(Menus.DASHBOARD)
    public Dashboard dashboard(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b) {
        return reports.dashboard(scope.resolve(me, b));
    }

    @GetMapping("/trial-balance")
    @Checkpoint(Menus.TRIAL_BALANCE)
    public TrialBalance trialBalance(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return reports.trialBalance(scope.resolve(me, b), asOf);
    }

    @GetMapping("/profit-loss")
    @Checkpoint(Menus.PROFIT_LOSS)
    public ProfitLoss profitLoss(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        period(from, to);
        return reports.profitLoss(scope.resolve(me, b), from, to);
    }

    @GetMapping("/balance-sheet")
    @Checkpoint(Menus.BALANCE_SHEET)
    public BalanceSheet balanceSheet(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return reports.balanceSheet(scope.resolve(me, b), asOf);
    }

    @GetMapping("/ledger/{ledgerId}")
    @Checkpoint({Menus.LEDGER_REPORT, Menus.OUTSTANDING})
    public LedgerStatement ledger(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                  @PathVariable Long ledgerId,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        period(from, to);
        return reports.ledgerStatement(scope.resolve(me, b), ledgerId, from, to);
    }

    @GetMapping("/stock")
    @Checkpoint(Menus.STOCK_SUMMARY)
    public StockSummary stock(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        period(from, to);
        return reports.stockSummary(scope.resolve(me, b), from, to);
    }

    @GetMapping("/outstanding")
    @Checkpoint(Menus.OUTSTANDING)
    public Outstanding outstanding(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return reports.outstanding(scope.resolve(me, b), asOf);
    }

    @GetMapping("/gst")
    @Checkpoint(Menus.GST_SUMMARY)
    public GstSummary gst(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        period(from, to);
        return reports.gst(scope.resolve(me, b), from, to);
    }

    private static void period(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw ApiException.badRequest("The start date is after the end date");
        if (from.plusYears(5).isBefore(to)) throw ApiException.badRequest("Choose a period of 5 years or less");
    }
}
