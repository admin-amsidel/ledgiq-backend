/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.controller;

import com.ledgiq.backend.dto.VoucherDtos.VoucherRequest;
import com.ledgiq.backend.dto.VoucherDtos.VoucherSummary;
import com.ledgiq.backend.dto.VoucherDtos.VoucherView;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.entity.VoucherClass;
import com.ledgiq.backend.exception.ApiException;
import com.ledgiq.backend.security.AuthUser;
import com.ledgiq.backend.security.Checkpoint;
import com.ledgiq.backend.security.Menus;
import com.ledgiq.backend.service.BrandScope;
import com.ledgiq.backend.service.MenuAccessService;
import com.ledgiq.backend.service.VoucherService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Vouchers of the company in X-Brand-Id. Entering or changing one needs that voucher type's menu (Sales invoice,
 * Money received...); the day book lists them; cancelling needs its own tick.
 */
@RestController
@RequestMapping("/api/vouchers")
@RequiredArgsConstructor
public class VoucherController {

    private final VoucherService vouchers;
    private final MenuAccessService menuAccess;
    private final BrandScope scope;

    @GetMapping
    @Checkpoint({Menus.DAY_BOOK, Menus.LEDGER_REPORT})
    public List<VoucherSummary> list(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                     @RequestParam(required = false) VoucherClass type) {
        return vouchers.list(scope.resolve(me, b), from, to, type);
    }

    @GetMapping("/{id}")
    @Checkpoint({Menus.DAY_BOOK, Menus.LEDGER_REPORT, Menus.VCH_SALES, Menus.VCH_PURCHASE, Menus.VCH_RECEIPT, Menus.VCH_PAYMENT,
            Menus.VCH_JOURNAL, Menus.VCH_CONTRA, Menus.VCH_CREDIT_NOTE, Menus.VCH_DEBIT_NOTE, Menus.VCH_QUOTATION})
    public VoucherView get(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                           @PathVariable Long id) {
        return vouchers.view(scope.resolve(me, b), id);
    }

    @PostMapping("/preview")
    public VoucherView preview(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                               @Valid @RequestBody VoucherRequest req) {
        allowed(me, req.voucherClass());
        return vouchers.preview(scope.resolve(me, b), req);
    }

    @PostMapping
    public VoucherView create(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                              @Valid @RequestBody VoucherRequest req) {
        allowed(me, req.voucherClass());
        Brand brand = scope.resolve(me, b);
        return vouchers.create(me, brand, req);
    }

    @PutMapping("/{id}")
    public VoucherView update(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                              @PathVariable Long id, @Valid @RequestBody VoucherRequest req) {
        allowed(me, req.voucherClass());
        return vouchers.update(me, scope.resolve(me, b), id, req);
    }

    @PostMapping("/{id}/cancel")
    @Checkpoint(Menus.VCH_CANCEL)
    public VoucherView cancel(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                              @PathVariable Long id) {
        return vouchers.cancel(me, scope.resolve(me, b), id);
    }

    private void allowed(AuthUser me, VoucherClass c) {
        if (c == null || !menuAccess.can(me, Menus.VOUCHER_MENU.get(c.name()))) {
            throw ApiException.forbidden("You do not have access to " + (c == null ? "this entry type" : c.label()) + " entries. Ask your admin.");
        }
    }
}
