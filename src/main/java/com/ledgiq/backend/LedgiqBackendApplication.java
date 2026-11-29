/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Ledgiq: billing and accounting for one or more companies (brands), with GST. */
@SpringBootApplication
public class LedgiqBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(LedgiqBackendApplication.class, args);
    }
}
