/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.security;

import com.ledgiq.backend.entity.AppUser;
import com.ledgiq.backend.entity.Role;

/**
 * The signed-in person, in controllers as {@code @AuthenticationPrincipal AuthUser me}. Built from the database on
 * every request, so a role or company change applies at once. brandId null = works in every company.
 */
public record AuthUser(Long id, String userId, String name, Role role, Long brandId) {

    public static AuthUser of(AppUser u) {
        return new AuthUser(u.getId(), u.getUserId(), u.getName(), u.getRole(), u.getBrand() == null ? null : u.getBrand().getId());
    }

    public boolean isOwner() {
        return role == Role.OWNER;
    }

    public boolean isAdmin() {
        return role == Role.OWNER || role == Role.ADMIN;
    }

    /** May work in this company: an owner, or anyone without a company of their own, or that company's people. */
    public boolean worksIn(Long brand) {
        return isOwner() || brandId == null || brandId.equals(brand);
    }
}
