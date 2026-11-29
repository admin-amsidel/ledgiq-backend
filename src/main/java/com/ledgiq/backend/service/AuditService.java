/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import com.ledgiq.backend.entity.AuditEntry;
import com.ledgiq.backend.repository.AuditEntryRepository;
import com.ledgiq.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;

/** Writes the edit log: every change to masters and vouchers, in the same transaction as the change. */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditEntryRepository repository;

    public void record(AuthUser me, Long brandId, String entity, Long entityId, String action, String detail) {
        AuditEntry e = new AuditEntry();
        e.setBrandId(brandId);
        e.setUserId(me == null ? "system" : me.userId());
        e.setEntity(entity);
        e.setEntityId(entityId);
        e.setAction(action);
        e.setDetail(detail != null && detail.length() > 2000 ? detail.substring(0, 2000) : detail);
        e.setAt(Instant.now());
        repository.save(e);
    }
}
