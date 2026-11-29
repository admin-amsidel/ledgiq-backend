/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import com.ledgiq.backend.dto.MasterDtos.BrandRequest;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.exception.ApiException;
import com.ledgiq.backend.repository.BrandRepository;
import com.ledgiq.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.Set;

/**
 * Companies (brands). Everyone sees the companies they work in; owners add companies, and owners and admins change
 * them. A new company is set up at once with its groups, ledgers, voucher types and units (CompanySetupService).
 */
@Service
@RequiredArgsConstructor
public class BrandService {

    /** The colour sets of brand-palette.ts in ledgiq-web; null = the standard violet. */
    public static final Set<String> PALETTES = Set.of("PORTAL", "VIVID", "SOFT", "BOLD", "EARTH", "BLUSH");

    private final BrandRepository brands;
    private final CompanySetupService setup;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<Brand> list(AuthUser me) {
        return brands.findAllByOrderByNameAsc().stream().filter(b -> me.worksIn(b.getId())).toList();
    }

    @Transactional
    public Brand create(AuthUser me, BrandRequest req) {
        if (!me.isOwner()) {
            throw ApiException.forbidden("Only an owner can add companies");
        }
        if (brands.existsByCodeIgnoreCase(req.code().trim())) {
            throw ApiException.conflict("Code " + req.code() + " is already used by another company");
        }
        Brand b = new Brand();
        apply(b, req);
        brands.save(b);
        setup.setUp(b);
        audit.record(me, b.getId(), "COMPANY", b.getId(), "CREATE", b.getCode() + " " + b.getName());
        return b;
    }

    @Transactional
    public Brand update(AuthUser me, Long id, BrandRequest req) {
        if (!me.isAdmin() || !me.worksIn(id)) {
            throw ApiException.forbidden("You cannot change this company");
        }
        Brand b = brands.findById(id).orElseThrow(() -> ApiException.notFound("Company"));
        if (!b.getCode().equalsIgnoreCase(req.code().trim()) && brands.existsByCodeIgnoreCase(req.code().trim())) {
            throw ApiException.conflict("Code " + req.code() + " is already used by another company");
        }
        apply(b, req);
        audit.record(me, b.getId(), "COMPANY", b.getId(), "UPDATE", b.getCode() + " " + b.getName());
        return b;
    }

    /** A data URL of a PNG, JPEG or WebP image; about 600 KB of image at most (the web app shrinks logos before upload). */
    private static final Pattern LOGO = Pattern.compile("^data:image/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+$");
    public static final int LOGO_MAX_CHARS = 800_000;

    /** The company's logo as a data URL, or null when it has none. Anyone who works in the company may read it. */
    @Transactional(readOnly = true)
    public String logo(AuthUser me, Long id) {
        if (!me.worksIn(id)) throw ApiException.notFound("Company");
        return brands.findById(id).orElseThrow(() -> ApiException.notFound("Company")).getLogo();
    }

    /** Sets (or with null, removes) the logo printed on invoices and quotations. Owners and admins. */
    @Transactional
    public Brand setLogo(AuthUser me, Long id, String dataUrl) {
        if (!me.isAdmin() || !me.worksIn(id)) {
            throw ApiException.forbidden("You cannot change this company");
        }
        Brand b = brands.findById(id).orElseThrow(() -> ApiException.notFound("Company"));
        String logo = UserService.blank(dataUrl);
        if (logo != null) {
            if (logo.length() > LOGO_MAX_CHARS) throw ApiException.badRequest("The logo is too large: use an image under 500 KB");
            if (!LOGO.matcher(logo).matches()) throw ApiException.badRequest("The logo must be a PNG, JPEG or WebP image");
        }
        b.setLogo(logo);
        b.setLogoUpdatedAt(logo == null ? null : LocalDateTime.now());
        audit.record(me, b.getId(), "COMPANY", b.getId(), logo == null ? "LOGO_REMOVE" : "LOGO", b.getCode() + " " + b.getName());
        return b;
    }

    private static void apply(Brand b, BrandRequest r) {
        String palette = UserService.blank(r.colorPalette());
        if (palette != null && !PALETTES.contains(palette)) {
            throw ApiException.badRequest("Unknown colour set " + palette);
        }
        b.setCode(r.code().trim().toUpperCase(Locale.ROOT));
        b.setName(r.name().trim());
        b.setLegalName(UserService.blank(r.legalName()));
        b.setActive(r.active() == null || r.active());
        b.setAddress(UserService.blank(r.address()));
        b.setStateCode(r.stateCode());
        String gst = UserService.blank(r.gstNumber());
        if (gst != null && !gst.startsWith(r.stateCode())) {
            throw ApiException.badRequest("The GSTIN starts with the state code: " + r.stateCode() + "...");
        }
        b.setGstNumber(gst);
        b.setPan(UserService.blank(r.pan()));
        b.setContactNumber(UserService.blank(r.contactNumber()));
        b.setEmail(UserService.blank(r.email()));
        b.setBankName(UserService.blank(r.bankName()));
        b.setBankAccountNumber(UserService.blank(r.bankAccountNumber()));
        b.setIfscCode(UserService.blank(r.ifscCode()));
        b.setUpiId(UserService.blank(r.upiId()));
        b.setColorPalette(palette);
        String dark = UserService.blank(r.docColorDark()), accent = UserService.blank(r.docColorAccent());
        b.setDocColorDark(dark == null ? null : dark.toLowerCase(Locale.ROOT));
        b.setDocColorAccent(accent == null ? null : accent.toLowerCase(Locale.ROOT));
        b.setFyStartMonth(r.fyStartMonth() == null ? 4 : r.fyStartMonth());
        b.setBooksFrom(r.booksFrom());
        b.setInventoryEnabled(r.inventoryEnabled() == null || r.inventoryEnabled());
        b.setGstEnabled(r.gstEnabled() == null || r.gstEnabled());
        b.setRoundOffEnabled(r.roundOffEnabled() == null || r.roundOffEnabled());
        b.setNegativeStockAllowed(Boolean.TRUE.equals(r.negativeStockAllowed()));
    }
}
