/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import com.ledgiq.backend.dto.AuthDtos.UserRequest;
import com.ledgiq.backend.dto.AuthDtos.UserView;
import com.ledgiq.backend.entity.AppUser;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.entity.Role;
import com.ledgiq.backend.exception.ApiException;
import com.ledgiq.backend.repository.AppUserRepository;
import com.ledgiq.backend.repository.BrandRepository;
import com.ledgiq.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Users: owners manage everyone; an admin manages the users of their own company (every company without one), and
 * can never make owners or admins, so nobody can give themselves more rights.
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final AppUserRepository users;
    private final BrandRepository brands;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<UserView> list(AuthUser me) {
        return users.findAllByOrderByNameAsc().stream()
                .filter(u -> me.isOwner() || me.brandId() == null || (u.getBrand() != null && me.brandId().equals(u.getBrand().getId())))
                .map(UserView::of).toList();
    }

    @Transactional
    public UserView create(AuthUser me, UserRequest req) {
        if (users.existsByUserIdIgnoreCase(req.userId().trim())) {
            throw ApiException.conflict("User ID " + req.userId() + " is already taken");
        }
        AuthService.checkPinPolicy(req.pin());
        AppUser u = new AppUser();
        u.setUserId(req.userId().trim());
        u.setPasswordHash(encoder.encode(req.pin()));
        u.setMustChangePin(true);
        apply(me, u, req);
        users.save(u);
        audit.record(me, u.getBrand() == null ? null : u.getBrand().getId(), "USER", u.getId(), "CREATE", u.getUserId() + " as " + u.getRole());
        return UserView.of(u);
    }

    @Transactional
    public UserView update(AuthUser me, Long id, UserRequest req) {
        AppUser u = manageable(me, id);
        if (!u.getUserId().equalsIgnoreCase(req.userId().trim()) && users.existsByUserIdIgnoreCase(req.userId().trim())) {
            throw ApiException.conflict("User ID " + req.userId() + " is already taken");
        }
        u.setUserId(req.userId().trim());
        boolean wasActive = u.isActive();
        apply(me, u, req);
        if (wasActive && !u.isActive()) {
            u.setPinChangedAt(Instant.now());
        }
        audit.record(me, u.getBrand() == null ? null : u.getBrand().getId(), "USER", u.getId(), "UPDATE", u.getUserId() + " " + u.getRole() + (u.isActive() ? "" : " (disabled)"));
        return UserView.of(u);
    }

    @Transactional
    public void resetPin(AuthUser me, Long id, String pin) {
        AppUser u = manageable(me, id);
        AuthService.checkPinPolicy(pin);
        u.setPasswordHash(encoder.encode(pin));
        u.setMustChangePin(true);
        u.setFailedAttempts(0);
        u.setLockedUntil(null);
        u.setPinChangedAt(Instant.now());
        audit.record(me, u.getBrand() == null ? null : u.getBrand().getId(), "USER", u.getId(), "RESET_PIN", u.getUserId());
    }

    private void apply(AuthUser me, AppUser u, UserRequest req) {
        if (!me.isOwner() && (req.role() == Role.OWNER || req.role() == Role.ADMIN)) {
            throw ApiException.forbidden("Only an owner can make owners and admins");
        }
        Long brandId = req.brandId();
        if (!me.isOwner() && me.brandId() != null) {
            brandId = me.brandId();
        }
        Brand brand = brandId == null ? null : brands.findById(brandId).orElseThrow(() -> ApiException.notFound("Company"));
        if (brand == null && req.role() != Role.OWNER && req.role() != Role.ADMIN) {
            throw ApiException.badRequest("Choose the company this person works in");
        }
        u.setName(req.name().trim());
        u.setEmail(blank(req.email()));
        u.setPhone(blank(req.phone()));
        u.setRole(req.role());
        u.setBrand(brand);
        u.setActive(req.active() == null || req.active());
    }

    private AppUser manageable(AuthUser me, Long id) {
        AppUser u = users.findWithBrandById(id).orElseThrow(() -> ApiException.notFound("User"));
        if (u.getId().equals(me.id())) {
            throw ApiException.badRequest("Change your own details under My profile and Change PIN");
        }
        if (!me.isOwner()) {
            if (u.getRole() == Role.OWNER || u.getRole() == Role.ADMIN) {
                throw ApiException.forbidden("Only an owner can change owners and admins");
            }
            if (me.brandId() != null && (u.getBrand() == null || !me.brandId().equals(u.getBrand().getId()))) {
                throw ApiException.forbidden("This user works in another company");
            }
        }
        return u;
    }

    static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
