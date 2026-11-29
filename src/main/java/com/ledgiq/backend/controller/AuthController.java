/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.controller;

import com.ledgiq.backend.dto.AuthDtos.AccessView;
import com.ledgiq.backend.dto.AuthDtos.ChangePinRequest;
import com.ledgiq.backend.dto.AuthDtos.LoginRequest;
import com.ledgiq.backend.dto.AuthDtos.LoginResponse;
import com.ledgiq.backend.dto.AuthDtos.UserView;
import com.ledgiq.backend.security.AuthUser;
import com.ledgiq.backend.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService auth;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req.userId(), req.password());
    }

    @GetMapping("/me")
    public UserView me(@AuthenticationPrincipal AuthUser me) {
        return auth.me(me);
    }

    @PostMapping("/change-pin")
    public LoginResponse changePin(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody ChangePinRequest req) {
        return auth.changePin(me, req.currentPin(), req.newPin());
    }

    @GetMapping("/access")
    public AccessView access(@AuthenticationPrincipal AuthUser me) {
        return auth.access(me);
    }
}
