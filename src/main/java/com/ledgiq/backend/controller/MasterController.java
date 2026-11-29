/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.controller;

import com.ledgiq.backend.dto.MasterDtos.GroupRequest;
import com.ledgiq.backend.dto.MasterDtos.GroupView;
import com.ledgiq.backend.dto.MasterDtos.ItemRequest;
import com.ledgiq.backend.dto.MasterDtos.ItemView;
import com.ledgiq.backend.dto.MasterDtos.LedgerRequest;
import com.ledgiq.backend.dto.MasterDtos.LedgerView;
import com.ledgiq.backend.dto.MasterDtos.UnitRequest;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.entity.Unit;
import com.ledgiq.backend.security.AuthUser;
import com.ledgiq.backend.security.Checkpoint;
import com.ledgiq.backend.security.Menus;
import com.ledgiq.backend.service.BrandScope;
import com.ledgiq.backend.service.MasterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Masters of the company in X-Brand-Id. Reading them is open to anyone who enters vouchers or reads reports (they pick
 * ledgers and items there); changing them needs the master's own menu.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MasterController {

    private final MasterService masters;
    private final BrandScope scope;

    private Brand brand(AuthUser me, Long id) {
        return scope.resolve(me, id);
    }

    // groups
    @GetMapping("/groups")
    @Checkpoint({Menus.GROUPS, Menus.LEDGERS})
    public List<GroupView> groups(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b) {
        return masters.groups(brand(me, b));
    }

    @PostMapping("/groups")
    @Checkpoint(Menus.GROUPS)
    public GroupView createGroup(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                 @Valid @RequestBody GroupRequest req) {
        return masters.createGroup(me, brand(me, b), req);
    }

    @PutMapping("/groups/{id}")
    @Checkpoint(Menus.GROUPS)
    public GroupView updateGroup(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                 @PathVariable Long id, @Valid @RequestBody GroupRequest req) {
        return masters.updateGroup(me, brand(me, b), id, req);
    }

    @DeleteMapping("/groups/{id}")
    @Checkpoint(Menus.GROUPS)
    public void deleteGroup(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                            @PathVariable Long id) {
        masters.deleteGroup(me, brand(me, b), id);
    }

    // ledgers
    @GetMapping("/ledgers")
    @Checkpoint({Menus.LEDGERS, Menus.GROUPS, Menus.ITEMS, Menus.UNITS, Menus.VCH_SALES, Menus.VCH_PURCHASE, Menus.VCH_RECEIPT,
            Menus.VCH_PAYMENT, Menus.VCH_JOURNAL, Menus.VCH_CONTRA, Menus.VCH_CREDIT_NOTE, Menus.VCH_DEBIT_NOTE, Menus.DAY_BOOK,
            Menus.LEDGER_REPORT, Menus.STOCK_SUMMARY, Menus.OUTSTANDING, Menus.TRIAL_BALANCE})
    public List<LedgerView> ledgers(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b) {
        return masters.ledgers(brand(me, b));
    }

    @PostMapping("/ledgers")
    @Checkpoint(Menus.LEDGERS)
    public LedgerView createLedger(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                   @Valid @RequestBody LedgerRequest req) {
        return masters.createLedger(me, brand(me, b), req);
    }

    @PutMapping("/ledgers/{id}")
    @Checkpoint(Menus.LEDGERS)
    public LedgerView updateLedger(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                                   @PathVariable Long id, @Valid @RequestBody LedgerRequest req) {
        return masters.updateLedger(me, brand(me, b), id, req);
    }

    @DeleteMapping("/ledgers/{id}")
    @Checkpoint(Menus.LEDGERS)
    public void deleteLedger(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                             @PathVariable Long id) {
        masters.deleteLedger(me, brand(me, b), id);
    }

    // units
    @GetMapping("/units")
    @Checkpoint({Menus.UNITS, Menus.ITEMS, Menus.VCH_SALES, Menus.VCH_PURCHASE, Menus.VCH_CREDIT_NOTE, Menus.VCH_DEBIT_NOTE, Menus.STOCK_SUMMARY})
    public List<Unit> units(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b) {
        return masters.units(brand(me, b));
    }

    @PostMapping("/units")
    @Checkpoint(Menus.UNITS)
    public Unit createUnit(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                           @Valid @RequestBody UnitRequest req) {
        return masters.saveUnit(me, brand(me, b), null, req);
    }

    @PutMapping("/units/{id}")
    @Checkpoint(Menus.UNITS)
    public Unit updateUnit(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                           @PathVariable Long id, @Valid @RequestBody UnitRequest req) {
        return masters.saveUnit(me, brand(me, b), id, req);
    }

    @DeleteMapping("/units/{id}")
    @Checkpoint(Menus.UNITS)
    public void deleteUnit(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                           @PathVariable Long id) {
        masters.deleteUnit(me, brand(me, b), id);
    }

    // items
    @GetMapping("/items")
    @Checkpoint({Menus.ITEMS, Menus.VCH_SALES, Menus.VCH_PURCHASE, Menus.VCH_CREDIT_NOTE, Menus.VCH_DEBIT_NOTE, Menus.DAY_BOOK, Menus.STOCK_SUMMARY})
    public List<ItemView> items(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b) {
        return masters.items(brand(me, b));
    }

    @PostMapping("/items")
    @Checkpoint(Menus.ITEMS)
    public ItemView createItem(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                               @Valid @RequestBody ItemRequest req) {
        return masters.saveItem(me, brand(me, b), null, req);
    }

    @PutMapping("/items/{id}")
    @Checkpoint(Menus.ITEMS)
    public ItemView updateItem(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                               @PathVariable Long id, @Valid @RequestBody ItemRequest req) {
        return masters.saveItem(me, brand(me, b), id, req);
    }

    @DeleteMapping("/items/{id}")
    @Checkpoint(Menus.ITEMS)
    public void deleteItem(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long b,
                           @PathVariable Long id) {
        masters.deleteItem(me, brand(me, b), id);
    }
}
