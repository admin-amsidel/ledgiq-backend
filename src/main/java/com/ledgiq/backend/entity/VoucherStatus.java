/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

/** A voucher in the books (POSTED) or cancelled: a cancelled voucher keeps its number and posts nothing. */
public enum VoucherStatus {
    POSTED, CANCELLED
}
