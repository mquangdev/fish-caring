package com.fishcaring.controller;

import com.fishcaring.dto.AuthResponse;
import com.fishcaring.dto.GoogleLoginRequest;
import com.fishcaring.dto.LoginRequest;
import com.fishcaring.dto.RegisterRequest;
import com.fishcaring.service.AuthService;
import com.fishcaring.service.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
    @RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final CurrentUser currentUser;

    public AuthController(AuthService authService, CurrentUser currentUser) {
        this.authService = authService;
        this.currentUser = currentUser;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/google")
    public AuthResponse google(@Valid @RequestBody GoogleLoginRequest request) {
        return authService.loginWithGoogle(request);
    }

    /** Swaps a still-valid token for a fresh one, so people who keep using the app stay signed in. */
    @PostMapping("/refresh")
    public AuthResponse refresh() {
        return authService.refresh(currentUser.id());
    }
}
