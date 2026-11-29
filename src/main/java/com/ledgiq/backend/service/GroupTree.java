/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.service;

import com.ledgiq.backend.entity.AccountGroup;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A company's account groups in memory: the primary group above any group, and whether one sits under another. */
public final class GroupTree {

    private final Map<Long, AccountGroup> byId = new HashMap<>();
    private final List<AccountGroup> all;

    public GroupTree(List<AccountGroup> groups) {
        this.all = groups;
        groups.forEach(g -> byId.put(g.getId(), g));
    }

    public List<AccountGroup> all() {
        return all;
    }

    public AccountGroup get(Long id) {
        return byId.get(id);
    }

    public AccountGroup primaryOf(Long groupId) {
        AccountGroup g = byId.get(groupId);
        int guard = 0;
        while (g != null && g.getParentId() != null && guard++ < 50) {
            g = byId.get(g.getParentId());
        }
        return g;
    }

    /** The group is the named one or sits (at any depth) under it. */
    public boolean isUnder(Long groupId, String name) {
        AccountGroup g = byId.get(groupId);
        int guard = 0;
        while (g != null && guard++ < 50) {
            if (g.getName().equalsIgnoreCase(name)) return true;
            g = g.getParentId() == null ? null : byId.get(g.getParentId());
        }
        return false;
    }
}
