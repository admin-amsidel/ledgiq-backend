/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import com.ledgiq.backend.entity.AccountGroup;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.entity.GroupNature;
import com.ledgiq.backend.entity.Ledger;
import com.ledgiq.backend.entity.LedgerKind;
import com.ledgiq.backend.entity.Unit;
import com.ledgiq.backend.entity.VoucherClass;
import com.ledgiq.backend.entity.VoucherType;
import com.ledgiq.backend.repository.AccountGroupRepository;
import com.ledgiq.backend.repository.LedgerRepository;
import com.ledgiq.backend.repository.UnitRepository;
import com.ledgiq.backend.repository.VoucherTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Makes everything a new company needs to bill on day one, so nobody has to know accounting to start: the standard
 * chart of account groups, the Cash, Sales, Purchase, GST and Round Off ledgers, a voucher type per class and common
 * units. Runs once per company (skipped when it already has groups).
 */
@Service
@RequiredArgsConstructor
public class CompanySetupService {

    public static final String SUNDRY_DEBTORS = "Sundry Debtors";
    public static final String SUNDRY_CREDITORS = "Sundry Creditors";
    public static final String BANK_ACCOUNTS = "Bank Accounts";

    private final AccountGroupRepository groups;
    private final LedgerRepository ledgers;
    private final VoucherTypeRepository voucherTypes;
    private final UnitRepository units;

    private record G(String name, String parent, GroupNature nature, boolean grossProfit) {
    }

    /** The standard groups: primary groups first, then the sub-groups under them. */
    private static final G[] GROUPS = {
            new G("Capital Account", null, GroupNature.LIABILITY, false),
            new G("Loans (Liability)", null, GroupNature.LIABILITY, false),
            new G("Current Liabilities", null, GroupNature.LIABILITY, false),
            new G("Suspense Account", null, GroupNature.LIABILITY, false),
            new G("Fixed Assets", null, GroupNature.ASSET, false),
            new G("Investments", null, GroupNature.ASSET, false),
            new G("Current Assets", null, GroupNature.ASSET, false),
            new G("Sales Accounts", null, GroupNature.INCOME, true),
            new G("Direct Incomes", null, GroupNature.INCOME, true),
            new G("Indirect Incomes", null, GroupNature.INCOME, false),
            new G("Purchase Accounts", null, GroupNature.EXPENSE, true),
            new G("Direct Expenses", null, GroupNature.EXPENSE, true),
            new G("Indirect Expenses", null, GroupNature.EXPENSE, false),
            new G("Reserves & Surplus", "Capital Account", GroupNature.LIABILITY, false),
            new G("Secured Loans", "Loans (Liability)", GroupNature.LIABILITY, false),
            new G("Unsecured Loans", "Loans (Liability)", GroupNature.LIABILITY, false),
            new G("Bank OD Accounts", "Loans (Liability)", GroupNature.LIABILITY, false),
            new G("Duties & Taxes", "Current Liabilities", GroupNature.LIABILITY, false),
            new G("Provisions", "Current Liabilities", GroupNature.LIABILITY, false),
            new G(SUNDRY_CREDITORS, "Current Liabilities", GroupNature.LIABILITY, false),
            new G(SUNDRY_DEBTORS, "Current Assets", GroupNature.ASSET, false),
            new G("Cash-in-Hand", "Current Assets", GroupNature.ASSET, false),
            new G(BANK_ACCOUNTS, "Current Assets", GroupNature.ASSET, false),
            new G("Stock-in-Hand", "Current Assets", GroupNature.ASSET, false),
            new G("Deposits (Asset)", "Current Assets", GroupNature.ASSET, false),
            new G("Loans & Advances (Asset)", "Current Assets", GroupNature.ASSET, false),
    };

    @Transactional
    public void setUp(Brand brand) {
        Long b = brand.getId();
        if (groups.countByBrandId(b) > 0) {
            return;
        }
        Map<String, AccountGroup> made = new HashMap<>();
        int order = 0;
        for (G g : GROUPS) {
            AccountGroup group = new AccountGroup();
            group.setBrandId(b);
            group.setName(g.name());
            group.setNature(g.nature());
            group.setPrimaryGroup(g.parent() == null);
            group.setParentId(g.parent() == null ? null : made.get(g.parent()).getId());
            group.setAffectsGrossProfit(g.grossProfit());
            group.setSystemGroup(true);
            group.setSortOrder(order += 10);
            made.put(g.name(), groups.save(group));
        }
        ledger(b, made, "Cash", "Cash-in-Hand", LedgerKind.CASH);
        ledger(b, made, "Capital", "Capital Account", LedgerKind.GENERAL);
        ledger(b, made, "Sales", "Sales Accounts", LedgerKind.SALES);
        ledger(b, made, "Purchase", "Purchase Accounts", LedgerKind.PURCHASE);
        ledger(b, made, "Output CGST", "Duties & Taxes", LedgerKind.OUTPUT_CGST);
        ledger(b, made, "Output SGST", "Duties & Taxes", LedgerKind.OUTPUT_SGST);
        ledger(b, made, "Output IGST", "Duties & Taxes", LedgerKind.OUTPUT_IGST);
        ledger(b, made, "Input CGST", "Duties & Taxes", LedgerKind.INPUT_CGST);
        ledger(b, made, "Input SGST", "Duties & Taxes", LedgerKind.INPUT_SGST);
        ledger(b, made, "Input IGST", "Duties & Taxes", LedgerKind.INPUT_IGST);
        ledger(b, made, "Round Off", "Indirect Expenses", LedgerKind.ROUND_OFF);

        for (VoucherClass c : VoucherClass.values()) {
            VoucherType t = new VoucherType();
            t.setBrandId(b);
            t.setVoucherClass(c);
            t.setName(c.label());
            t.setPrefix(c.defaultPrefix());
            t.setNextNumber(1);
            voucherTypes.save(t);
        }
        unit(b, "Nos", "Numbers", 0);
        unit(b, "Pcs", "Pieces", 0);
        unit(b, "Box", "Box", 0);
        unit(b, "Kg", "Kilograms", 3);
        unit(b, "Ltr", "Litres", 3);
        unit(b, "Mtr", "Metres", 2);
        unit(b, "Hrs", "Hours", 2);
    }

    private void ledger(Long brand, Map<String, AccountGroup> made, String name, String group, LedgerKind kind) {
        Ledger l = new Ledger();
        l.setBrandId(brand);
        l.setName(name);
        l.setGroupId(made.get(group).getId());
        l.setKind(kind);
        l.setSystemLedger(true);
        ledgers.save(l);
    }

    private void unit(Long brand, String symbol, String name, int decimals) {
        Unit u = new Unit();
        u.setBrandId(brand);
        u.setSymbol(symbol);
        u.setName(name);
        u.setDecimals(decimals);
        units.save(u);
    }
}
