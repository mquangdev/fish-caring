package com.fishcaring.controller;

import com.fishcaring.dto.AuthResponse;
import com.fishcaring.dto.ForgotPasswordRequest;
import com.fishcaring.dto.LoginRequest;
import com.fishcaring.dto.RegisterRequest;
import com.fishcaring.dto.ResetPasswordRequest;
import com.fishcaring.service.AuthService;
import com.fishcaring.service.CurrentUser;
import com.fishcaring.service.PasswordResetService;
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
    private final PasswordResetService passwordResetService;
    private final CurrentUser currentUser;

    public AuthController(AuthService authService, PasswordResetService passwordResetService,
                          CurrentUser currentUser) {
        this.authService = authService;
        this.passwordResetService = passwordResetService;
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

    /** Swaps a still-valid token for a fresh one, so people who keep using the app stay signed in. */
    @PostMapping("/refresh")
    public AuthResponse refresh() {
        return authService.refresh(currentUser.id());
    }

    /** Always answers 204, whether or not the email has an account, so it cannot be used to find out. */
    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.getEmail());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.getToken(), request.getPassword());
    }
}
