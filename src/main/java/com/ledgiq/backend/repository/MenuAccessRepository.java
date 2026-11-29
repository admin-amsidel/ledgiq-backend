/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.repository;

import com.ledgiq.backend.entity.AccessSubject;
import com.ledgiq.backend.entity.MenuAccess;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MenuAccessRepository extends JpaRepository<MenuAccess, Long> {

    List<MenuAccess> findBySubjectTypeAndSubjectKey(AccessSubject subjectType, String subjectKey);

    void deleteBySubjectTypeAndSubjectKey(AccessSubject subjectType, String subjectKey);
}
