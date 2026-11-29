/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

/**
 * The kinds of voucher. Item vouchers (sales, purchase and the two notes) have item lines and GST; the others have
 * ledger lines, each a debit or a credit.
 */
public enum VoucherClass {
    SALES("Sales", "SAL/"), PURCHASE("Purchase", "PUR/"), RECEIPT("Receipt", "RCT/"), PAYMENT("Payment", "PMT/"),
    JOURNAL("Journal", "JRN/"), CONTRA("Contra", "CTR/"), CREDIT_NOTE("Credit Note", "CN/"), DEBIT_NOTE("Debit Note", "DN/"),
    /** An offer to a customer: item lines with GST like a sales invoice, but it posts nothing and moves no stock. */
    QUOTATION("Quotation", "QTN/");

    private final String label;
    private final String prefix;

    VoucherClass(String label, String prefix) {
        this.label = label;
        this.prefix = prefix;
    }

    public String label() {
        return label;
    }

    public String defaultPrefix() {
        return prefix;
    }

    /** Has item lines with GST (sales, purchase, credit and debit notes, quotations). */
    public boolean isTrade() {
        return this == SALES || this == PURCHASE || this == CREDIT_NOTE || this == DEBIT_NOTE || this == QUOTATION;
    }

    /** Makes no postings and no stock moves (a quotation): the books never see it. */
    public boolean postsNothing() {
        return this == QUOTATION;
    }

    /** Goods go out (sales, debit note) rather than in (purchase, credit note). */
    public boolean isOutward() {
        return this == SALES || this == DEBIT_NOTE;
    }

    /** The party is a customer (sales side) rather than a supplier. */
    public boolean isSalesSide() {
        return this == SALES || this == CREDIT_NOTE || this == QUOTATION;
    }
}
