package com.fishcaring.exception;

import lombok.Getter;

/** The caller is not authenticated or gave wrong credentials (HTTP 401). */
@Getter
public class UnauthorizedException extends RuntimeException {

    public static final String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String UNAUTHORIZED = "UNAUTHORIZED";
    public static final String INVALID_GOOGLE_TOKEN = "INVALID_GOOGLE_TOKEN";

    private final String code;

    private UnauthorizedException(String code, String message) {
        super(message);
        this.code = code;
    }

    /** Same error for an unknown email and a wrong password, so the email is not revealed. */
    public static UnauthorizedException invalidCredentials() {
        return new UnauthorizedException(INVALID_CREDENTIALS, "Invalid email or password");
    }

    /** The Google token is forged, expired, for another app, or its email is not verified. */
    public static UnauthorizedException invalidGoogleToken() {
        return new UnauthorizedException(INVALID_GOOGLE_TOKEN, "Google sign-in could not be verified");
    }

    public static UnauthorizedException unauthorized() {
        return new UnauthorizedException(UNAUTHORIZED, "Authentication is required");
    }
}
