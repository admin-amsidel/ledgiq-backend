/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import com.ledgiq.backend.dto.MasterDtos.GroupRequest;
import com.ledgiq.backend.dto.MasterDtos.GroupView;
import com.ledgiq.backend.dto.MasterDtos.ItemRequest;
import com.ledgiq.backend.dto.MasterDtos.ItemView;
import com.ledgiq.backend.dto.MasterDtos.LedgerRequest;
import com.ledgiq.backend.dto.MasterDtos.LedgerView;
import com.ledgiq.backend.dto.MasterDtos.UnitRequest;
import com.ledgiq.backend.entity.AccountGroup;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.entity.GstRegType;
import com.ledgiq.backend.entity.Ledger;
import com.ledgiq.backend.entity.LedgerKind;
import com.ledgiq.backend.entity.StockItem;
import com.ledgiq.backend.entity.Unit;
import com.ledgiq.backend.exception.ApiException;
import com.ledgiq.backend.repository.AccountGroupRepository;
import com.ledgiq.backend.repository.LedgerRepository;
import com.ledgiq.backend.repository.PostingRepository;
import com.ledgiq.backend.repository.StockItemRepository;
import com.ledgiq.backend.repository.StockMoveRepository;
import com.ledgiq.backend.repository.UnitRepository;
import com.ledgiq.backend.repository.VoucherLineRepository;
import com.ledgiq.backend.repository.VoucherRepository;
import com.ledgiq.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The masters of one company: account groups, ledgers, units and items. Anything already used in an entry cannot be
 * deleted (switch it off instead); the ledgers and groups made with the company cannot be deleted at all.
 */
@Service
@RequiredArgsConstructor
public class MasterService {

    /** Kinds people may give a ledger; the tax and round-off ledgers are made with the company, one of each. */
    private static final Set<LedgerKind> CHOOSABLE = EnumSet.of(LedgerKind.GENERAL, LedgerKind.PARTY, LedgerKind.CASH,
            LedgerKind.BANK, LedgerKind.SALES, LedgerKind.PURCHASE);

    private final AccountGroupRepository groups;
    private final LedgerRepository ledgers;
    private final UnitRepository units;
    private final StockItemRepository items;
    private final PostingRepository postings;
    private final StockMoveRepository stockMoves;
    private final VoucherLineRepository voucherLines;
    private final VoucherRepository vouchers;
    private final AuditService audit;

    // ------------------------------------------------------------------ groups

    @Transactional(readOnly = true)
    public GroupTree tree(Long brandId) {
        return new GroupTree(groups.findByBrandIdOrderBySortOrderAscNameAsc(brandId));
    }

    @Transactional(readOnly = true)
    public List<GroupView> groups(Brand brand) {
        GroupTree tree = tree(brand.getId());
        return tree.all().stream().map(g -> groupView(tree, g)).toList();
    }

    @Transactional
    public GroupView createGroup(AuthUser me, Brand brand, GroupRequest req) {
        GroupTree tree = tree(brand.getId());
        AccountGroup parent = owned(tree, req.parentId());
        if (groups.findByBrandIdAndNameIgnoreCase(brand.getId(), req.name().trim()).isPresent()) {
            throw ApiException.conflict("A group named " + req.name() + " already exists");
        }
        AccountGroup g = new AccountGroup();
        g.setBrandId(brand.getId());
        g.setName(req.name().trim());
        g.setParentId(parent.getId());
        g.setNature(parent.getNature());
        g.setAffectsGrossProfit(parent.isAffectsGrossProfit());
        g.setSortOrder(parent.getSortOrder() + 1);
        groups.save(g);
        audit.record(me, brand.getId(), "GROUP", g.getId(), "CREATE", g.getName() + " under " + parent.getName());
        return groupView(new GroupTree(groups.findByBrandIdOrderBySortOrderAscNameAsc(brand.getId())), g);
    }

    @Transactional
    public GroupView updateGroup(AuthUser me, Brand brand, Long id, GroupRequest req) {
        GroupTree tree = tree(brand.getId());
        AccountGroup g = owned(tree, id);
        if (g.isSystemGroup()) {
            throw ApiException.badRequest("The standard groups cannot be changed; make a sub-group instead");
        }
        AccountGroup parent = owned(tree, req.parentId());
        if (tree.isUnder(parent.getId(), g.getName())) {
            throw ApiException.badRequest("A group cannot sit under itself");
        }
        groups.findByBrandIdAndNameIgnoreCase(brand.getId(), req.name().trim())
                .filter(o -> !o.getId().equals(id))
                .ifPresent(o -> { throw ApiException.conflict("A group named " + req.name() + " already exists"); });
        g.setName(req.name().trim());
        g.setParentId(parent.getId());
        g.setNature(parent.getNature());
        g.setAffectsGrossProfit(parent.isAffectsGrossProfit());
        audit.record(me, brand.getId(), "GROUP", g.getId(), "UPDATE", g.getName() + " under " + parent.getName());
        return groupView(tree(brand.getId()), g);
    }

    @Transactional
    public void deleteGroup(AuthUser me, Brand brand, Long id) {
        AccountGroup g = owned(tree(brand.getId()), id);
        if (g.isSystemGroup()) throw ApiException.badRequest("The standard groups cannot be deleted");
        if (groups.existsByParentId(id)) throw ApiException.badRequest("Move or delete the groups under it first");
        if (ledgers.existsByGroupId(id)) throw ApiException.badRequest("Move or delete the ledgers in it first");
        groups.delete(g);
        audit.record(me, brand.getId(), "GROUP", id, "DELETE", g.getName());
    }

    private static AccountGroup owned(GroupTree tree, Long id) {
        AccountGroup g = id == null ? null : tree.get(id);
        if (g == null) throw ApiException.notFound("Group");
        return g;
    }

    private static GroupView groupView(GroupTree tree, AccountGroup g) {
        AccountGroup parent = g.getParentId() == null ? null : tree.get(g.getParentId());
        AccountGroup primary = tree.primaryOf(g.getId());
        return new GroupView(g.getId(), g.getName(), g.getParentId(), parent == null ? null : parent.getName(),
                g.getNature().name(), g.isPrimaryGroup(), g.isSystemGroup(), primary == null ? null : primary.getName());
    }

    // ------------------------------------------------------------------ ledgers

    @Transactional(readOnly = true)
    public List<LedgerView> ledgers(Brand brand) {
        GroupTree tree = tree(brand.getId());
        return ledgers.findByBrandIdOrderByNameAsc(brand.getId()).stream().map(l -> ledgerView(tree, l)).toList();
    }

    @Transactional(readOnly = true)
    public Ledger ledger(Brand brand, Long id) {
        Ledger l = ledgers.findById(id).orElseThrow(() -> ApiException.notFound("Ledger"));
        if (!l.getBrandId().equals(brand.getId())) throw ApiException.notFound("Ledger");
        return l;
    }

    @Transactional
    public LedgerView createLedger(AuthUser me, Brand brand, LedgerRequest req) {
        GroupTree tree = tree(brand.getId());
        if (ledgers.existsByBrandIdAndNameIgnoreCase(brand.getId(), req.name().trim())) {
            throw ApiException.conflict("A ledger named " + req.name() + " already exists");
        }
        Ledger l = new Ledger();
        l.setBrandId(brand.getId());
        applyLedger(tree, brand, l, req);
        ledgers.save(l);
        audit.record(me, brand.getId(), "LEDGER", l.getId(), "CREATE", l.getName() + " in " + tree.get(l.getGroupId()).getName()
                + ", opening " + l.getOpeningBalance());
        return ledgerView(tree, l);
    }

    @Transactional
    public LedgerView updateLedger(AuthUser me, Brand brand, Long id, LedgerRequest req) {
        GroupTree tree = tree(brand.getId());
        Ledger l = ledger(brand, id);
        if (!l.getName().equalsIgnoreCase(req.name().trim()) && ledgers.existsByBrandIdAndNameIgnoreCase(brand.getId(), req.name().trim())) {
            throw ApiException.conflict("A ledger named " + req.name() + " already exists");
        }
        String before = l.getName() + ", opening " + l.getOpeningBalance();
        if (l.isSystemLedger()) {
            // keep what the posting engine relies on: kind and group
            LedgerKind kind = l.getKind();
            Long group = l.getGroupId();
            applyLedger(tree, brand, l, req);
            l.setKind(kind);
            l.setGroupId(group);
            l.setActive(true);
        } else {
            applyLedger(tree, brand, l, req);
        }
        audit.record(me, brand.getId(), "LEDGER", l.getId(), "UPDATE", before + " -> " + l.getName() + ", opening " + l.getOpeningBalance());
        return ledgerView(tree, l);
    }

    @Transactional
    public void deleteLedger(AuthUser me, Brand brand, Long id) {
        Ledger l = ledger(brand, id);
        if (l.isSystemLedger()) throw ApiException.badRequest("This ledger is needed by Ledgiq and cannot be deleted");
        if (postings.existsByLedgerId(id) || voucherLines.existsByLedgerId(id) || vouchers.existsByPartyLedgerId(id)) {
            throw ApiException.badRequest("This ledger has entries. Switch it off instead of deleting it.");
        }
        ledgers.delete(l);
        audit.record(me, brand.getId(), "LEDGER", id, "DELETE", l.getName());
    }

    private void applyLedger(GroupTree tree, Brand brand, Ledger l, LedgerRequest req) {
        AccountGroup group = owned(tree, req.groupId());
        LedgerKind kind = req.kind() != null ? req.kind() : guessKind(tree, group.getId());
        if (!CHOOSABLE.contains(kind) && kind != l.getKind()) {
            throw ApiException.badRequest("Choose General, Customer/Supplier, Cash, Bank, Sales or Purchase");
        }
        l.setName(req.name().trim());
        l.setAlias(UserService.blank(req.alias()));
        l.setGroupId(group.getId());
        l.setKind(kind);
        l.setOpeningBalance(req.openingBalance() == null ? BigDecimal.ZERO : Money.round(req.openingBalance()));
        l.setGstRegType(req.gstRegType());
        String gstin = UserService.blank(req.gstin());
        l.setGstin(gstin == null ? null : gstin.toUpperCase());
        String state = UserService.blank(req.stateCode());
        if (gstin != null) {
            state = gstin.substring(0, 2);
            if (l.getGstRegType() == null) l.setGstRegType(GstRegType.REGULAR);
        }
        l.setStateCode(state);
        l.setPan(UserService.blank(req.pan()));
        l.setPhone(UserService.blank(req.phone()));
        l.setEmail(UserService.blank(req.email()));
        l.setAddress(UserService.blank(req.address()));
        l.setCreditDays(req.creditDays());
        l.setCreditLimit(req.creditLimit());
        l.setActive(req.active() == null || req.active());
    }

    /** Under Sundry Debtors or Creditors = a customer or supplier; Bank Accounts = bank; Cash-in-Hand = cash. */
    static LedgerKind guessKind(GroupTree tree, Long groupId) {
        if (tree.isUnder(groupId, CompanySetupService.SUNDRY_DEBTORS) || tree.isUnder(groupId, CompanySetupService.SUNDRY_CREDITORS)) {
            return LedgerKind.PARTY;
        }
        if (tree.isUnder(groupId, CompanySetupService.BANK_ACCOUNTS) || tree.isUnder(groupId, "Bank OD Accounts")) return LedgerKind.BANK;
        if (tree.isUnder(groupId, "Cash-in-Hand")) return LedgerKind.CASH;
        if (tree.isUnder(groupId, "Sales Accounts")) return LedgerKind.SALES;
        if (tree.isUnder(groupId, "Purchase Accounts")) return LedgerKind.PURCHASE;
        return LedgerKind.GENERAL;
    }

    static LedgerView ledgerView(GroupTree tree, Ledger l) {
        AccountGroup g = tree.get(l.getGroupId());
        AccountGroup p = tree.primaryOf(l.getGroupId());
        return new LedgerView(l.getId(), l.getName(), l.getAlias(), l.getGroupId(), g == null ? null : g.getName(),
                p == null ? null : p.getName(), g == null ? null : g.getNature().name(), l.getKind(), l.getOpeningBalance(),
                l.getGstRegType(), l.getGstin(), l.getStateCode(), l.getPan(), l.getPhone(), l.getEmail(), l.getAddress(),
                l.getCreditDays(), l.getCreditLimit(), l.isActive(), l.isSystemLedger());
    }

    // ------------------------------------------------------------------ units

    @Transactional(readOnly = true)
    public List<Unit> units(Brand brand) {
        return units.findByBrandIdOrderBySymbolAsc(brand.getId());
    }

    @Transactional
    public Unit saveUnit(AuthUser me, Brand brand, Long id, UnitRequest req) {
        Unit u;
        if (id == null) {
            if (units.existsByBrandIdAndSymbolIgnoreCase(brand.getId(), req.symbol().trim())) {
                throw ApiException.conflict("Unit " + req.symbol() + " already exists");
            }
            u = new Unit();
            u.setBrandId(brand.getId());
        } else {
            u = unit(brand, id);
        }
        u.setSymbol(req.symbol().trim());
        u.setName(req.name().trim());
        u.setDecimals(req.decimals());
        units.save(u);
        audit.record(me, brand.getId(), "UNIT", u.getId(), id == null ? "CREATE" : "UPDATE", u.getSymbol());
        return u;
    }

    @Transactional
    public void deleteUnit(AuthUser me, Brand brand, Long id) {
        Unit u = unit(brand, id);
        if (items.existsByUnitId(id)) throw ApiException.badRequest("Items use this unit");
        units.delete(u);
        audit.record(me, brand.getId(), "UNIT", id, "DELETE", u.getSymbol());
    }

    private Unit unit(Brand brand, Long id) {
        Unit u = units.findById(id).orElseThrow(() -> ApiException.notFound("Unit"));
        if (!u.getBrandId().equals(brand.getId())) throw ApiException.notFound("Unit");
        return u;
    }

    // ------------------------------------------------------------------ items

    @Transactional(readOnly = true)
    public List<ItemView> items(Brand brand) {
        Map<Long, Unit> unitById = new HashMap<>();
        units.findByBrandIdOrderBySymbolAsc(brand.getId()).forEach(u -> unitById.put(u.getId(), u));
        Map<Long, BigDecimal> moved = new HashMap<>();
        for (Object[] r : stockMoves.totalsBefore(brand.getId(), LocalDate.of(9999, 12, 31))) {
            moved.put((Long) r[0], Money.n(r[1]).subtract(Money.n(r[2])));
        }
        return items.findByBrandIdOrderByNameAsc(brand.getId()).stream()
                .map(i -> itemView(i, unitById.get(i.getUnitId()), i.getOpeningQty().add(moved.getOrDefault(i.getId(), BigDecimal.ZERO))))
                .toList();
    }

    @Transactional(readOnly = true)
    public StockItem item(Brand brand, Long id) {
        StockItem i = items.findById(id).orElseThrow(() -> ApiException.notFound("Item"));
        if (!i.getBrandId().equals(brand.getId())) throw ApiException.notFound("Item");
        return i;
    }

    @Transactional
    public ItemView saveItem(AuthUser me, Brand brand, Long id, ItemRequest req) {
        StockItem i;
        if (id == null) {
            if (items.existsByBrandIdAndNameIgnoreCase(brand.getId(), req.name().trim())) {
                throw ApiException.conflict("An item named " + req.name() + " already exists");
            }
            i = new StockItem();
            i.setBrandId(brand.getId());
        } else {
            i = item(brand, id);
            if (!i.getName().equalsIgnoreCase(req.name().trim()) && items.existsByBrandIdAndNameIgnoreCase(brand.getId(), req.name().trim())) {
                throw ApiException.conflict("An item named " + req.name() + " already exists");
            }
        }
        Unit u = unit(brand, req.unitId());
        boolean service = Boolean.TRUE.equals(req.service());
        i.setName(req.name().trim());
        i.setSku(UserService.blank(req.sku()));
        i.setHsnSac(UserService.blank(req.hsnSac()));
        i.setUnitId(u.getId());
        i.setGstRate(req.gstRate());
        i.setSalePrice(Money.round(Money.orZero(req.salePrice())));
        i.setPurchasePrice(Money.round(Money.orZero(req.purchasePrice())));
        i.setOpeningQty(service ? BigDecimal.ZERO : Money.qty(Money.orZero(req.openingQty())));
        i.setOpeningRate(service ? BigDecimal.ZERO : Money.round(Money.orZero(req.openingRate())));
        i.setReorderLevel(req.reorderLevel());
        i.setService(service);
        i.setActive(req.active() == null || req.active());
        items.save(i);
        audit.record(me, brand.getId(), "ITEM", i.getId(), id == null ? "CREATE" : "UPDATE",
                i.getName() + ", GST " + i.getGstRate() + "%, opening " + i.getOpeningQty() + " @ " + i.getOpeningRate());
        BigDecimal moved = stockMoves.movedTo(i.getId(), LocalDate.of(9999, 12, 31));
        return itemView(i, u, i.getOpeningQty().add(moved));
    }

    @Transactional
    public void deleteItem(AuthUser me, Brand brand, Long id) {
        StockItem i = item(brand, id);
        if (voucherLines.existsByItemId(id)) throw ApiException.badRequest("This item has entries. Switch it off instead of deleting it.");
        items.delete(i);
        audit.record(me, brand.getId(), "ITEM", id, "DELETE", i.getName());
    }

    private static ItemView itemView(StockItem i, Unit u, BigDecimal inStock) {
        return new ItemView(i.getId(), i.getName(), i.getSku(), i.getHsnSac(), i.getUnitId(), u == null ? null : u.getSymbol(),
                u == null ? 0 : u.getDecimals(), i.getGstRate(), i.getSalePrice(), i.getPurchasePrice(), i.getOpeningQty(),
                i.getOpeningRate(), i.getReorderLevel(), i.isService(), i.isActive(), i.isService() ? null : inStock);
    }
}
