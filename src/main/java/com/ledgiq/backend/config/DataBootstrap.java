/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.config;

import com.ledgiq.backend.entity.AppUser;
import com.ledgiq.backend.entity.Brand;
import com.ledgiq.backend.entity.Role;
import com.ledgiq.backend.repository.AppUserRepository;
import com.ledgiq.backend.repository.BrandRepository;
import com.ledgiq.backend.service.CompanySetupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * First start on an empty schema: the first company (BRAND_CODE / BRAND_NAME), set up ready to bill, and one owner
 * (OWNER_USER_ID / OWNER_PASSWORD) who must choose a new PIN at first sign-in. Every later start: nothing.
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class DataBootstrap implements ApplicationRunner {

    private final BrandRepository brands;
    private final AppUserRepository users;
    private final CompanySetupService setup;
    private final PasswordEncoder encoder;
    private final TransactionTemplate transactions;

    @Value("${app.bootstrap.owner.user-id}")
    private String ownerUserId;
    @Value("${app.bootstrap.owner.password}")
    private String ownerPin;
    @Value("${app.bootstrap.owner.name}")
    private String ownerName;
    @Value("${app.bootstrap.brand.code}")
    private String brandCode;
    @Value("${app.bootstrap.brand.name}")
    private String brandName;
    @Value("${app.bootstrap.brand.state-code}")
    private String brandState;

    @Override
    public void run(ApplicationArguments args) {
        transactions.executeWithoutResult(status -> {
            if (brands.count() == 0) {
                Brand b = new Brand();
                b.setCode(brandCode);
                b.setName(brandName);
                b.setStateCode(brandState);
                brands.save(b);
                setup.setUp(b);
                log.info("First company created: {} - {} (rename it on the Companies page)", brandCode, brandName);
            }
            if (users.count() == 0) {
                AppUser owner = new AppUser();
                owner.setUserId(ownerUserId);
                owner.setName(ownerName);
                owner.setRole(Role.OWNER);
                owner.setPasswordHash(encoder.encode(ownerPin));
                owner.setMustChangePin(true);
                users.save(owner);
                log.info("First owner created: user ID '{}' (must choose a new PIN at first sign-in)", ownerUserId);
            }
        });
    }
}
