/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A menu or sub-menu with its checkpoint number and keyboard shortcut, kept in step with security/Menus.java. */
@Entity
@Table(name = "menus")
@Getter
@Setter
@NoArgsConstructor
public class MenuItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 400)
    private String description;

    @Column(nullable = false, unique = true)
    private int checkpoint;

    @Column(length = 40)
    private String parentCode;

    /** The web app's page; null = a group or a permission that is not a page. */
    @Column(length = 120)
    private String path;

    @Column(length = 40)
    private String icon;

    /** The key that opens it from anywhere, e.g. F8 or Alt+L. */
    @Column(length = 20)
    private String shortcut;

    @Column(nullable = false)
    private int sortOrder;
}
