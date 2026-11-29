/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.config;

import com.ledgiq.backend.entity.AccessSubject;
import com.ledgiq.backend.entity.MenuAccess;
import com.ledgiq.backend.entity.MenuItem;
import com.ledgiq.backend.repository.MenuAccessRepository;
import com.ledgiq.backend.repository.MenuItemRepository;
import com.ledgiq.backend.security.Menus;
import com.ledgiq.backend.service.MenuAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Keeps the menus table in step with {@link Menus} on every start (names, checkpoints, paths, shortcuts), and on the
 * first start gives each role its default menus (Menus.DEFAULT_ACCESS). Owners always have every menu.
 */
@Component
@Order(2)
@RequiredArgsConstructor
public class MenuBootstrap implements ApplicationRunner {

    private final MenuItemRepository menus;
    private final MenuAccessRepository access;
    private final MenuAccessService menuAccess;
    private final TransactionTemplate transactions;

    @Override
    public void run(ApplicationArguments args) {
        transactions.executeWithoutResult(status -> {
            Map<String, MenuItem> existing = menus.findAll().stream().collect(Collectors.toMap(MenuItem::getCode, m -> m));
            Set<String> known = Menus.ALL.stream().map(Menus.Def::code).collect(Collectors.toSet());
            existing.values().stream().filter(m -> !known.contains(m.getCode())).forEach(menus::delete);
            menus.flush();
            int order = 0;
            for (Menus.Def d : Menus.ALL) {
                MenuItem m = existing.getOrDefault(d.code(), new MenuItem());
                m.setCode(d.code());
                m.setName(d.name());
                m.setDescription(d.description());
                m.setCheckpoint(d.checkpoint());
                m.setParentCode(d.parent());
                m.setPath(d.path());
                m.setIcon(d.icon());
                m.setShortcut(d.shortcut());
                m.setSortOrder(order += 10);
                menus.save(m);
            }
            if (access.count() == 0) {
                for (Map.Entry<String, List<String>> e : Menus.DEFAULT_ACCESS.entrySet()) {
                    e.getValue().forEach(c -> access.save(new MenuAccess(AccessSubject.ROLE, e.getKey(), c)));
                }
            }
        });
        menuAccess.reload();
    }
}
