package com.fishcaring.service;

import com.fishcaring.object.GoogleIdentity;

/** Checks a Google ID token and says who it belongs to. */
public interface GoogleTokenVerifier {

    /** False when no Google client id is set, so "Sign in with Google" is off. */
    boolean isConfigured();

    /**
     * Verifies the signature, issuer, audience (this app's client id), expiry and nonce.
     *
     * @throws com.fishcaring.exception.UnauthorizedException when anything does not check out
     */
    GoogleIdentity verify(String idToken, String nonce);
}
