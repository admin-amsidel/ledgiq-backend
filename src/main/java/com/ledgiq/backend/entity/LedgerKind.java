/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

/** What a ledger is used for. The posting engine finds the tax, sales, purchase and round-off ledgers by kind. */
public enum LedgerKind {
    GENERAL, PARTY, CASH, BANK, SALES, PURCHASE, OUTPUT_CGST, OUTPUT_SGST, OUTPUT_IGST, INPUT_CGST, INPUT_SGST, INPUT_IGST, ROUND_OFF;

    public boolean isCashOrBank() {
        return this == CASH || this == BANK;
    }
}
