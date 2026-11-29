/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

/** Whose menu access a row is: one user (key = user id) or a role (key = OWNER, ADMIN...). */
public enum AccessSubject {
    USER, ROLE
}
