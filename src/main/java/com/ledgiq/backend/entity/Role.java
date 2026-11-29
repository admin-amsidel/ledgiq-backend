/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

/** Who someone is in Ledgiq. OWNER: everything, every company. ADMIN: their company (or every company without one). The rest follow menu access. */
public enum Role {
    OWNER, ADMIN, ACCOUNTANT, BILLING, VIEWER
}
