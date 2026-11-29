/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.security;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ledgiq's menus and sub-menus with their checkpoint numbers and keyboard shortcuts, kept in the menus table at start-up
 * (MenuBootstrap). A new page gets a line here, an Angular route, and a @Checkpoint on its API. The web app builds its
 * sidebar, its Ctrl+K command bar and its shortcut keys from what /api/auth/access returns, so one line here does all.
 * My profile and Change PIN are always available and are not listed.
 */
public final class Menus {

    public static final String DASHBOARD = "DASHBOARD";
    public static final String MASTERS = "MASTERS";
    public static final String LEDGERS = "LEDGERS";
    public static final String GROUPS = "GROUPS";
    public static final String ITEMS = "ITEMS";
    public static final String UNITS = "UNITS";
    public static final String VOUCHERS = "VOUCHERS";
    public static final String VCH_SALES = "VCH_SALES";
    public static final String VCH_PURCHASE = "VCH_PURCHASE";
    public static final String VCH_RECEIPT = "VCH_RECEIPT";
    public static final String VCH_PAYMENT = "VCH_PAYMENT";
    public static final String VCH_JOURNAL = "VCH_JOURNAL";
    public static final String VCH_CONTRA = "VCH_CONTRA";
    public static final String VCH_CREDIT_NOTE = "VCH_CREDIT_NOTE";
    public static final String VCH_DEBIT_NOTE = "VCH_DEBIT_NOTE";
    public static final String VCH_QUOTATION = "VCH_QUOTATION";
    public static final String DAY_BOOK = "DAY_BOOK";
    /** Not a page: cancelling a posted voucher. Its own tick: giving Vouchers does not give it. */
    public static final String VCH_CANCEL = "VCH_CANCEL";
    public static final String REPORTS = "REPORTS";
    public static final String TRIAL_BALANCE = "TRIAL_BALANCE";
    public static final String PROFIT_LOSS = "PROFIT_LOSS";
    public static final String BALANCE_SHEET = "BALANCE_SHEET";
    public static final String LEDGER_REPORT = "LEDGER_REPORT";
    public static final String STOCK_SUMMARY = "STOCK_SUMMARY";
    public static final String OUTSTANDING = "OUTSTANDING";
    public static final String GST_SUMMARY = "GST_SUMMARY";
    public static final String ADMIN = "ADMIN";
    public static final String COMPANIES = "COMPANIES";
    public static final String USERS = "USERS";
    public static final String MENU_ACCESS = "MENU_ACCESS";
    public static final String AUDIT_LOG = "AUDIT_LOG";

    /** Sub-menus that a tick on their parent does not give: each needs its own tick (or "*"). */
    public static final Set<String> OWN_TICK = Set.of(VCH_CANCEL);

    /** The voucher menu for each voucher class, for the voucher APIs. */
    public static final Map<String, String> VOUCHER_MENU = Map.of(
            "SALES", VCH_SALES, "PURCHASE", VCH_PURCHASE, "RECEIPT", VCH_RECEIPT, "PAYMENT", VCH_PAYMENT,
            "JOURNAL", VCH_JOURNAL, "CONTRA", VCH_CONTRA, "CREDIT_NOTE", VCH_CREDIT_NOTE, "DEBIT_NOTE", VCH_DEBIT_NOTE,
            "QUOTATION", VCH_QUOTATION);

    /** A menu: checkpoint number, parent, the web app's page (null = a group or a permission), icon, shortcut. */
    public record Def(String code, String name, String description, int checkpoint, String parent, String path,
                      String icon, String shortcut) {
    }

    public static final List<Def> ALL = List.of(
            new Def(DASHBOARD, "Dashboard", "Today's business at a glance: sales, purchases, money to collect and pay, cash, stock", 100, null, "/portal/dashboard", "pi-th-large", "Alt+H"),

            new Def(MASTERS, "Masters", "Customers, suppliers, accounts and items", 1000, null, null, "pi-book", null),
            new Def(LEDGERS, "Ledgers", "Customers, suppliers, banks, expenses: every account, with opening balances", 1001, MASTERS, "/portal/masters/ledgers", "pi-users", "Alt+L"),
            new Def(GROUPS, "Account groups", "The chart of accounts: the groups ledgers sit in", 1002, MASTERS, "/portal/masters/groups", "pi-sitemap", null),
            new Def(ITEMS, "Items", "Goods and services you sell or buy, with HSN, GST rate, prices and opening stock", 1003, MASTERS, "/portal/masters/items", "pi-box", "Alt+I"),
            new Def(UNITS, "Units", "Units of measure: Nos, Kg, Box...", 1004, MASTERS, "/portal/masters/units", "pi-hashtag", null),

            new Def(VOUCHERS, "Billing & entries", "Invoices, bills, receipts, payments and journals", 2000, null, null, "pi-receipt", null),
            new Def(VCH_SALES, "Sales invoice", "Bill a customer: items, GST worked out by itself, print or share", 2001, VOUCHERS, "/portal/vouchers/new/SALES", "pi-shopping-cart", "F8"),
            new Def(VCH_PURCHASE, "Purchase bill", "Record a supplier's bill: stock comes in, input GST is claimed", 2002, VOUCHERS, "/portal/vouchers/new/PURCHASE", "pi-shopping-bag", "F9"),
            new Def(VCH_RECEIPT, "Money received", "Receipt: money in from a customer or anyone else, into cash or bank", 2003, VOUCHERS, "/portal/vouchers/new/RECEIPT", "pi-download", "F6"),
            new Def(VCH_PAYMENT, "Money paid", "Payment: money out to a supplier or for an expense, from cash or bank", 2004, VOUCHERS, "/portal/vouchers/new/PAYMENT", "pi-upload", "F5"),
            new Def(VCH_JOURNAL, "Journal", "Adjustments between accounts (depreciation, provisions, transfers)", 2005, VOUCHERS, "/portal/vouchers/new/JOURNAL", "pi-sync", "F7"),
            new Def(VCH_CONTRA, "Cash & bank transfer", "Contra: cash deposited, withdrawn, or moved between banks", 2006, VOUCHERS, "/portal/vouchers/new/CONTRA", "pi-arrow-right-arrow-left", "F4"),
            new Def(VCH_CREDIT_NOTE, "Sales return", "Credit note: goods a customer returned, or a discount after the invoice", 2007, VOUCHERS, "/portal/vouchers/new/CREDIT_NOTE", "pi-replay", "Ctrl+F8"),
            new Def(VCH_DEBIT_NOTE, "Purchase return", "Debit note: goods sent back to a supplier", 2008, VOUCHERS, "/portal/vouchers/new/DEBIT_NOTE", "pi-reply", "Ctrl+F9"),
            new Def(DAY_BOOK, "Day book", "Every entry by date: open, change, print or cancel it", 2009, VOUCHERS, "/portal/vouchers", "pi-list", "Alt+Y"),
            new Def(VCH_QUOTATION, "Quotation", "Offer a price to a customer: items, GST, door & window drawings; posts nothing until it becomes an invoice", 2011, VOUCHERS, "/portal/vouchers/new/QUOTATION", "pi-file-edit", "Alt+Q"),
            new Def(VCH_CANCEL, "Cancel entries", "Cancel a posted entry (it keeps its number and posts nothing). Its own tick", 2010, VOUCHERS, null, "pi-ban", null),

            new Def(REPORTS, "Reports", "Financial statements, books, stock and GST", 3000, null, null, "pi-chart-bar", null),
            new Def(TRIAL_BALANCE, "Trial balance", "Every ledger's debit or credit balance on a date", 3001, REPORTS, "/portal/reports/trial-balance", "pi-list-check", "Alt+T"),
            new Def(PROFIT_LOSS, "Profit & loss", "Income, expenses, gross and net profit for a period", 3002, REPORTS, "/portal/reports/profit-loss", "pi-chart-line", "Alt+P"),
            new Def(BALANCE_SHEET, "Balance sheet", "What the business owns and owes on a date", 3003, REPORTS, "/portal/reports/balance-sheet", "pi-building-columns", "Alt+B"),
            new Def(LEDGER_REPORT, "Ledger statement", "One account's entries with running balance", 3004, REPORTS, "/portal/reports/ledger", "pi-file", "Alt+R"),
            new Def(STOCK_SUMMARY, "Stock summary", "Each item's opening, in, out, closing quantity and value", 3005, REPORTS, "/portal/reports/stock", "pi-warehouse", "Alt+S"),
            new Def(OUTSTANDING, "Money to collect & pay", "Customers who owe you and suppliers you owe", 3006, REPORTS, "/portal/reports/outstanding", "pi-wallet", "Alt+O"),
            new Def(GST_SUMMARY, "GST summary", "Output and input GST, net payable, and the HSN summary for returns", 3007, REPORTS, "/portal/reports/gst", "pi-percentage", "Alt+G"),

            new Def(ADMIN, "Administration", "Companies, users and who may open what", 9000, null, null, "pi-cog", null),
            new Def(COMPANIES, "Companies", "Your companies (brands): GST details, bank, colours, settings", 9001, ADMIN, "/portal/admin/companies", "pi-briefcase", null),
            new Def(USERS, "Users", "Who signs in, their role and company, PIN resets", 9002, ADMIN, "/portal/admin/users", "pi-user-edit", null),
            new Def(MENU_ACCESS, "Menu access", "Which menus each role or user may open", 9003, ADMIN, "/portal/admin/menu-access", "pi-shield", null),
            new Def(AUDIT_LOG, "Edit log", "Every change to masters and entries: who, when, what", 9004, ADMIN, "/portal/admin/audit", "pi-history", null));

    /** First start: what each role gets (by checkpoint; a parent gives its sub-menus). Owners always have "*". */
    public static final Map<String, List<String>> DEFAULT_ACCESS = Map.of(
            "ADMIN", List.of("*"),
            "ACCOUNTANT", List.of("100", "1000", "2000", "2010", "3000", "9004"),
            "BILLING", List.of("100", "1001", "1003", "2001", "2003", "2007", "2009", "2011", "3006"),
            "VIEWER", List.of("100", "3000"));

    private Menus() {
    }
}
