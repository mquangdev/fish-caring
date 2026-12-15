package com.fishcaring.exception;

/** The password reset link is unknown, expired or already used (HTTP 400 {@code INVALID_RESET_TOKEN}). */
public class InvalidResetTokenException extends RuntimeException {

    public InvalidResetTokenException() {
        super("Reset link is invalid or has expired");
    }
}
