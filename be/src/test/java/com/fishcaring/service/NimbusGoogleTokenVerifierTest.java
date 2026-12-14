package com.fishcaring.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fishcaring.exception.UnauthorizedException;
import com.fishcaring.object.GoogleIdentity;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Tokens are signed here with a throwaway RSA key standing in for Google's, so no network is needed. */
class NimbusGoogleTokenVerifierTest {

    private static final String CLIENT_ID = "123-abc.apps.googleusercontent.com";
    private static final String NONCE = "nonce-1";

    private static RSAKey googleKey;
    private static RSAKey otherKey;
    private static NimbusGoogleTokenVerifier verifier;

    @BeforeAll
    static void setUp() throws Exception {
        googleKey = new RSAKeyGenerator(2048).keyID("g1").generate();
        otherKey = new RSAKeyGenerator(2048).keyID("g2").generate();
        verifier = new NimbusGoogleTokenVerifier(Optional.of(CLIENT_ID),
                NimbusJwtDecoder.withPublicKey(googleKey.toRSAPublicKey()).build());
    }

    private static JwtClaimsSet.Builder claims() {
        Instant now = Instant.now();
        return JwtClaimsSet.builder()
                .issuer("https://accounts.google.com")
                .audience(List.of(CLIENT_ID))
                .subject("1234567890")
                .issuedAt(now.minusSeconds(5))
                .expiresAt(now.plus(Duration.ofHours(1)))
                .claim("nonce", NONCE)
                .claim("email", "alice@example.com")
                .claim("email_verified", true)
                .claim("name", "Alice Nguyen");
    }

    private static String sign(JwtClaimsSet claims, RSAKey key) {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(key.getKeyID()).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static void assertRejected(String token, String nonce) {
        assertThatThrownBy(() -> verifier.verify(token, nonce))
                .isInstanceOfSatisfying(UnauthorizedException.class,
                        e -> assertThat(e.getCode()).isEqualTo("INVALID_GOOGLE_TOKEN"));
    }

    @Test
    void aValidTokenGivesTheIdentity() {
        GoogleIdentity identity = verifier.verify(sign(claims().build(), googleKey), NONCE);

        assertThat(identity.getSub()).isEqualTo("1234567890");
        assertThat(identity.getEmail()).isEqualTo("alice@example.com");
        assertThat(identity.getEmailVerified()).isTrue();
        assertThat(identity.getName()).isEqualTo("Alice Nguyen");
    }

    @Test
    void bothIssuerSpellingsOfGoogleAreAccepted() {
        assertThat(verifier.verify(sign(claims().issuer("accounts.google.com").build(), googleKey), NONCE)).isNotNull();
    }

    @Test
    void anUnverifiedEmailIsReportedAsSuch() {
        GoogleIdentity identity = verifier.verify(sign(claims().claim("email_verified", false).build(), googleKey), NONCE);

        assertThat(identity.getEmailVerified()).isFalse();
    }

    @Test
    void aTokenForAnotherAppIsRejected() {
        assertRejected(sign(claims().audience(List.of("someone-else.apps.googleusercontent.com")).build(), googleKey), NONCE);
    }

    @Test
    void aTokenFromAnotherIssuerIsRejected() {
        assertRejected(sign(claims().issuer("https://evil.example.com").build(), googleKey), NONCE);
    }

    @Test
    void aWrongOrMissingNonceIsRejected() {
        String token = sign(claims().build(), googleKey);
        assertRejected(token, "another-nonce");
        assertRejected(token, null);
    }

    @Test
    void anExpiredTokenIsRejected() {
        Instant past = Instant.now().minus(Duration.ofHours(3));
        assertRejected(sign(claims().issuedAt(past).expiresAt(past.plusSeconds(60)).build(), googleKey), NONCE);
    }

    @Test
    void aTokenSignedWithAnotherKeyIsRejected() {
        assertRejected(sign(claims().build(), otherKey), NONCE);
    }

    @Test
    void garbageIsRejected() {
        assertRejected("not.a.token", NONCE);
        assertRejected("", NONCE);
    }

    @Test
    void aTokenWithoutAnEmailIsRejected() {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("https://accounts.google.com").audience(List.of(CLIENT_ID)).subject("1")
                .issuedAt(Instant.now().minusSeconds(5)).expiresAt(Instant.now().plusSeconds(600))
                .claim("nonce", NONCE).build();

        assertRejected(sign(claims, googleKey), NONCE);
    }

    @Test
    void withoutAClientIdItIsNotConfiguredAndRejectsEverything() {
        NimbusGoogleTokenVerifier off = new NimbusGoogleTokenVerifier(Optional.empty(),
                NimbusJwtDecoder.withPublicKey(googleKeyPublic()).build());

        assertThat(off.isConfigured()).isFalse();
        assertThat(verifier.isConfigured()).isTrue();
        assertThatThrownBy(() -> off.verify(sign(claims().build(), googleKey), NONCE))
                .isInstanceOf(UnauthorizedException.class);
    }

    private static java.security.interfaces.RSAPublicKey googleKeyPublic() {
        try {
            return googleKey.toRSAPublicKey();
        } catch (com.nimbusds.jose.JOSEException e) {
            throw new IllegalStateException(e);
        }
    }
}
