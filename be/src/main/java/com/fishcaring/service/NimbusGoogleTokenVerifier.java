package com.fishcaring.service;

import com.fishcaring.config.AppProperties;
import com.fishcaring.exception.UnauthorizedException;
import com.fishcaring.object.GoogleIdentity;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

/**
 * Verifies Google ID tokens with Spring's Nimbus decoder (already used for our own tokens): the RS256
 * signature is checked against Google's public keys, which are downloaded once and cached.
 */
@Service
public class NimbusGoogleTokenVerifier implements GoogleTokenVerifier {

    static final String GOOGLE_KEYS_URL = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    private final Optional<String> clientId;
    private final JwtDecoder decoder;

    @Autowired
    public NimbusGoogleTokenVerifier(AppProperties props) {
        this(props.googleClientId(), NimbusJwtDecoder.withJwkSetUri(GOOGLE_KEYS_URL).build());
    }

    NimbusGoogleTokenVerifier(Optional<String> clientId, JwtDecoder decoder) {
        this.clientId = clientId;
        this.decoder = decoder;
    }

    @Override
    public boolean isConfigured() {
        return clientId.isPresent();
    }

    @Override
    public GoogleIdentity verify(String idToken, String nonce) {
        String expectedAudience = clientId.orElseThrow(UnauthorizedException::invalidGoogleToken);
        Jwt jwt;
        try {
            // the default validators also check the expiry time
            jwt = decoder.decode(idToken);
        } catch (JwtException e) {
            throw UnauthorizedException.invalidGoogleToken();
        }

        String issuer = jwt.getClaimAsString("iss");
        List<String> audience = jwt.getAudience();
        boolean valid = issuer != null && ISSUERS.contains(issuer)
                && audience != null && audience.contains(expectedAudience)
                && nonce != null && nonce.equals(jwt.getClaimAsString("nonce"))
                && jwt.getSubject() != null && !jwt.getSubject().isBlank()
                && jwt.getClaimAsString("email") != null;
        if (!valid) {
            throw UnauthorizedException.invalidGoogleToken();
        }
        return new GoogleIdentity(jwt.getSubject(), jwt.getClaimAsString("email"),
                Boolean.TRUE.equals(jwt.getClaim("email_verified")), jwt.getClaimAsString("name"));
    }
}
