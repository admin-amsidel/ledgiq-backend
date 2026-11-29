/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.exception.ApiException;
import com.ledgiq.backend.repository.BrandRepository;
import com.ledgiq.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The company a call works in: the X-Brand-Id header the web app sends (its company switcher), checked against the
 * person. Someone tied to one company always works in that one.
 */
@Component
@RequiredArgsConstructor
public class BrandScope {

    public static final String HEADER = "X-Brand-Id";

    private final BrandRepository brands;

    public Brand resolve(AuthUser me, Long requested) {
        Long id = requested != null ? requested : me.brandId();
        if (id == null) {
            throw ApiException.badRequest("Choose a company first");
        }
        if (!me.worksIn(id)) {
            throw ApiException.forbidden("You do not work in this company");
        }
        Brand brand = brands.findById(id).orElseThrow(() -> ApiException.notFound("Company"));
        if (!brand.isActive()) {
            throw ApiException.badRequest("This company is switched off. An owner can switch it on under Companies.");
        }
        return brand;
    }
}
