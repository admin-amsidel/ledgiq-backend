/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

/** What an account group holds: assets and liabilities go to the Balance Sheet, income and expenses to Profit and Loss. */
public enum GroupNature {
    ASSET, LIABILITY, INCOME, EXPENSE;

    public boolean isProfitAndLoss() {
        return this == INCOME || this == EXPENSE;
    }
}
