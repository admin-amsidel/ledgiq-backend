/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.dto;

import com.ledgiq.backend.entity.AppUser;
import com.ledgiq.backend.entity.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** Sign-in, the signed-in person, users and menu access. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(@NotBlank(message = "Enter your user ID") String userId,
                               @NotBlank(message = "Enter your PIN") String password) {
    }

    public record LoginResponse(String token, String tokenType, Instant expiresAt, UserView user) {
    }

    public record ChangePinRequest(@NotBlank(message = "Enter your current PIN") String currentPin,
                                   @NotBlank(message = "Enter a new PIN") String newPin) {
    }

    public record UserView(Long id, String userId, String name, String email, String phone, Role role, Long brandId,
                           String brandCode, String brandName, boolean active, boolean mustChangePin) {

        public static UserView of(AppUser u) {
            return new UserView(u.getId(), u.getUserId(), u.getName(), u.getEmail(), u.getPhone(), u.getRole(),
                    u.getBrand() == null ? null : u.getBrand().getId(),
                    u.getBrand() == null ? null : u.getBrand().getCode(),
                    u.getBrand() == null ? null : u.getBrand().getName(), u.isActive(), u.isMustChangePin());
        }
    }

    /** New user (pin required) or a change (pin ignored; use reset). */
    public record UserRequest(@NotBlank(message = "Enter a user ID") @Size(max = 40) String userId,
                              @NotBlank(message = "Enter the name") @Size(max = 120) String name,
                              @Size(max = 150) String email,
                              @Size(max = 20) String phone,
                              @NotNull(message = "Choose a role") Role role,
                              Long brandId,
                              Boolean active,
                              String pin) {
    }

    public record ResetPinRequest(@NotBlank(message = "Enter a temporary PIN") String newPin) {
    }

    /** A menu the person may open, with the sub-menus they may open. */
    public record MenuNode(String code, String name, String description, int checkpoint, String path, String icon,
                           String shortcut, List<MenuNode> children) {
    }

    /** all: every menu ("*"); codes: every menu code allowed; menus: the allowed tree, for the sidebar. */
    public record AccessView(boolean all, List<String> codes, List<MenuNode> menus) {
    }

    /** One user's or role's ticks, as stored. */
    public record AccessTicks(String subjectType, String subjectKey, List<String> checkpoints) {
    }
}
