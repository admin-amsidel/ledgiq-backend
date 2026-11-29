/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.controller;

import com.ledgiq.backend.dto.AuthDtos.AccessTicks;
import com.ledgiq.backend.dto.AuthDtos.ResetPinRequest;
import com.ledgiq.backend.dto.AuthDtos.UserRequest;
import com.ledgiq.backend.dto.AuthDtos.UserView;
import com.ledgiq.backend.dto.MasterDtos.BrandRequest;
import com.ledgiq.backend.entity.AccessSubject;
import com.ledgiq.backend.entity.AuditEntry;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.exception.ApiException;
import com.ledgiq.backend.repository.AuditEntryRepository;
import com.ledgiq.backend.security.AuthUser;
import com.ledgiq.backend.security.Checkpoint;
import com.ledgiq.backend.security.Menus;
import com.ledgiq.backend.service.BrandScope;
import com.ledgiq.backend.service.BrandService;
import com.ledgiq.backend.service.MenuAccessService;
import com.ledgiq.backend.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/** Companies, users, menu access and the edit log. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AdminController {

    private final BrandService brands;
    private final UserService users;
    private final MenuAccessService menuAccess;
    private final AuditEntryRepository auditLog;
    private final BrandScope scope;

    /** Everyone: the companies they work in (the company switcher). */
    @GetMapping("/brands")
    public List<Brand> brands(@AuthenticationPrincipal AuthUser me) {
        return brands.list(me);
    }

    @PostMapping("/brands")
    @Checkpoint(Menus.COMPANIES)
    public Brand createBrand(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody BrandRequest req) {
        return brands.create(me, req);
    }

    @PutMapping("/brands/{id}")
    @Checkpoint(Menus.COMPANIES)
    public Brand updateBrand(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @Valid @RequestBody BrandRequest req) {
        return brands.update(me, id, req);
    }

    /** Everyone in the company: its logo for printed invoices and quotations ({"dataUrl": null} when it has none). */
    @GetMapping("/brands/{id}/logo")
    public Map<String, String> logo(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        Map<String, String> out = new HashMap<>();
        out.put("dataUrl", brands.logo(me, id));
        return out;
    }

    /** Sets the logo: {"dataUrl": "data:image/png;base64,..."}; an empty dataUrl removes it. */
    @PutMapping("/brands/{id}/logo")
    @Checkpoint(Menus.COMPANIES)
    public Brand setLogo(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @RequestBody Map<String, String> body) {
        return brands.setLogo(me, id, body == null ? null : body.get("dataUrl"));
    }

    @GetMapping("/users")
    @Checkpoint(Menus.USERS)
    public List<UserView> users(@AuthenticationPrincipal AuthUser me) {
        return users.list(me);
    }

    @PostMapping("/users")
    @Checkpoint(Menus.USERS)
    public UserView createUser(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody UserRequest req) {
        return users.create(me, req);
    }

    @PutMapping("/users/{id}")
    @Checkpoint(Menus.USERS)
    public UserView updateUser(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @Valid @RequestBody UserRequest req) {
        return users.update(me, id, req);
    }

    @PostMapping("/users/{id}/reset-pin")
    @Checkpoint(Menus.USERS)
    public void resetPin(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @Valid @RequestBody ResetPinRequest req) {
        users.resetPin(me, id, req.newPin());
    }

    /** Every menu with its checkpoint, for the Menu access screen. */
    @GetMapping("/menu-access/menus")
    @Checkpoint(Menus.MENU_ACCESS)
    public List<Menus.Def> menus() {
        return Menus.ALL;
    }

    @GetMapping("/menu-access/{type}/{key}")
    @Checkpoint(Menus.MENU_ACCESS)
    public AccessTicks ticks(@PathVariable String type, @PathVariable String key) {
        AccessSubject t = subject(type);
        return new AccessTicks(t.name(), key, menuAccess.ticksOf(t, key));
    }

    @PutMapping("/menu-access/{type}/{key}")
    @Checkpoint(Menus.MENU_ACCESS)
    public AccessTicks setTicks(@AuthenticationPrincipal AuthUser me, @PathVariable String type, @PathVariable String key,
                                @RequestBody AccessTicks body) {
        AccessSubject t = subject(type);
        menuAccess.replace(t, key, body.checkpoints() == null ? List.of() : body.checkpoints());
        return new AccessTicks(t.name(), key, menuAccess.ticksOf(t, key));
    }

    @GetMapping("/audit")
    @Checkpoint(Menus.AUDIT_LOG)
    public List<AuditEntry> audit(@AuthenticationPrincipal AuthUser me, @RequestHeader(value = BrandScope.HEADER, required = false) Long brandId,
                                  @RequestParam(defaultValue = "200") int limit) {
        Brand brand = scope.resolve(me, brandId);
        return auditLog.findByBrandIdOrderByAtDesc(brand.getId(), PageRequest.of(0, Math.min(Math.max(limit, 1), 1000)));
    }

    private static AccessSubject subject(String type) {
        try {
            return AccessSubject.valueOf(type.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Type is USER or ROLE");
        }
    }
}
