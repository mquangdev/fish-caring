package com.fishcaring.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fishcaring.repository.PasswordResetTokenRepository;
import com.fishcaring.repository.UserRepository;
import com.fishcaring.service.MailSender;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HexFormat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Forgot and reset password through the full stack (security, controller, service, JDBC on H2). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PasswordResetControllerTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordResetTokenRepository tokens;
    @Autowired
    private Clock clock;
    @MockitoBean
    private MailSender mailSender;

    @BeforeEach
    void emailIsOn() {
        when(mailSender.enabled()).thenReturn(true);
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions register(String email, String password) throws Exception {
        return postJson("/api/auth/register",
                "{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"displayName\":\"Alice\"}");
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private ResultActions forgot(String email) throws Exception {
        return postJson("/api/auth/forgot-password", "{\"email\":\"" + email + "\"}");
    }

    private ResultActions reset(String token, String password) throws Exception {
        return postJson("/api/auth/reset-password", "{\"token\":\"" + token + "\",\"password\":\"" + password + "\"}");
    }

    private long userId(String email) {
        return users.findByEmail(email).orElseThrow().getId();
    }

    private static String sha256(String secret) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)));
    }

    /** Stores a link for the user the way the service would, and returns its secret. */
    private String givenLink(String email, String secret, LocalDateTime expiresAt) throws Exception {
        tokens.insert(userId(email), sha256(secret), expiresAt, LocalDateTime.now(clock));
        return secret;
    }

    private int tokenCount() {
        return jdbc.sql("SELECT COUNT(*) FROM password_reset_tokens").query(Integer.class).single();
    }

    // ---- forgot-password ----

    @Test
    void forgotPasswordForAKnownEmailAnswers204AndStoresOnlyAHash() throws Exception {
        register("alice@example.com", "old-password-1").andExpect(status().isCreated());

        forgot("alice@example.com").andExpect(status().isNoContent()).andExpect(content().string(""));

        assertThat(tokenCount()).isEqualTo(1);
        String stored = jdbc.sql("SELECT token_hash FROM password_reset_tokens").query(String.class).single();
        assertThat(stored).hasSize(64).matches("[0-9a-f]+");
    }

    @Test
    void forgotPasswordForAnUnknownEmailLooksTheSameAndStoresNothing() throws Exception {
        forgot("nobody@example.com").andExpect(status().isNoContent()).andExpect(content().string(""));

        assertThat(tokenCount()).isZero();
        verify(mailSender, never()).send(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void forgotPasswordRejectsABadEmail() throws Exception {
        forgot("not-an-email").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.email").exists());
        postJson("/api/auth/forgot-password", "{}").andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordIgnoresAStaleAuthorizationHeader() throws Exception {
        mvc.perform(post("/api/auth/forgot-password").header("Authorization", "Bearer expired.or.wrong")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"nobody@example.com\"}"))
                .andExpect(status().isNoContent());
    }

    // ---- reset-password ----

    @Test
    void aValidLinkChangesThePasswordAndOnlyWorksOnce() throws Exception {
        register("alice@example.com", "old-password-1").andExpect(status().isCreated());
        String secret = givenLink("alice@example.com", "secret-one", LocalDateTime.now(clock).plusMinutes(10));

        reset(secret, "new-password-2").andExpect(status().isNoContent());

        login("alice@example.com", "new-password-2").andExpect(status().isOk());
        login("alice@example.com", "old-password-1").andExpect(status().isUnauthorized());
        reset(secret, "another-pass-3").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));
        assertThat(tokenCount()).isZero();
    }

    @Test
    void anExpiredLinkIsRejectedAndLeavesThePasswordAlone() throws Exception {
        register("alice@example.com", "old-password-1").andExpect(status().isCreated());
        String secret = givenLink("alice@example.com", "secret-old", LocalDateTime.now(clock).minusMinutes(1));

        reset(secret, "new-password-2").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));

        login("alice@example.com", "old-password-1").andExpect(status().isOk());
    }

    @Test
    void anUnknownLinkIsRejected() throws Exception {
        reset("never-issued", "new-password-2").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));
    }

    @Test
    void theNewPasswordFollowsTheSameLengthRulesAsRegister() throws Exception {
        register("alice@example.com", "old-password-1").andExpect(status().isCreated());
        String secret = givenLink("alice@example.com", "secret-two", LocalDateTime.now(clock).plusMinutes(10));

        reset(secret, "short").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
        reset(secret, "x".repeat(73)).andExpect(status().isBadRequest());
        postJson("/api/auth/reset-password", "{\"password\":\"new-password-2\"}").andExpect(status().isBadRequest());

        // a rejected attempt does not burn the link
        reset(secret, "new-password-2").andExpect(status().isNoContent());
    }

    @Test
    void aLinkOnlyChangesItsOwnersPasswordAndEndsOnlyTheirOtherLinks() throws Exception {
        register("alice@example.com", "alice-password-1").andExpect(status().isCreated());
        register("bob@example.com", "bob-password-1").andExpect(status().isCreated());
        LocalDateTime later = LocalDateTime.now(clock).plusMinutes(10);
        String aliceLink = givenLink("alice@example.com", "alice-secret", later);
        givenLink("alice@example.com", "alice-second", later);
        givenLink("bob@example.com", "bob-secret", later);

        reset(aliceLink, "alice-new-pass-2").andExpect(status().isNoContent());

        login("alice@example.com", "alice-new-pass-2").andExpect(status().isOk());
        login("bob@example.com", "bob-password-1").andExpect(status().isOk());
        assertThat(tokenCount()).isEqualTo(1); // only Bob's link is left
        reset("alice-second", "alice-other-pass-3").andExpect(status().isBadRequest());
        reset("bob-secret", "bob-new-pass-2").andExpect(status().isNoContent());
    }
}
