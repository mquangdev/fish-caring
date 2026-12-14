package com.fishcaring.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fishcaring.exception.UnauthorizedException;
import com.fishcaring.object.GoogleIdentity;
import com.fishcaring.service.GoogleTokenVerifier;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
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
import tools.jackson.databind.ObjectMapper;

/** Full stack on H2 with the real migrations; only the check of Google's token is replaced. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GoogleLoginControllerTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private GoogleTokenVerifier verifier;

    @BeforeEach
    void setUp() {
        when(verifier.isConfigured()).thenReturn(true);
    }

    private void googleSays(String sub, String email, boolean verified, String name) {
        when(verifier.verify("good-token", "n1")).thenReturn(new GoogleIdentity(sub, email, verified, name));
    }

    private ResultActions google(String token, String nonce) throws Exception {
        return mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("idToken", token, "nonce", nonce))));
    }

    private int count(String sql) {
        return jdbc.sql(sql).query(Integer.class).single();
    }

    @Test
    void aNewPersonGetsAnAccountAndATokenThatWorks() throws Exception {
        googleSays("sub-1", "newbie@example.com", true, "Newbie");

        ResultActions result = google("good-token", "n1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("newbie@example.com"))
                .andExpect(jsonPath("$.user.displayName").value("Newbie"))
                .andExpect(content().string(not(containsString("password"))));
        String token = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.token");

        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("newbie@example.com"));
        assertThat(count("SELECT COUNT(*) FROM users WHERE google_sub = 'sub-1' AND password_hash IS NULL")).isEqualTo(1);
    }

    @Test
    void signingInAgainUsesTheSameAccount() throws Exception {
        googleSays("sub-1", "newbie@example.com", true, "Newbie");

        google("good-token", "n1").andExpect(status().isOk());
        google("good-token", "n1").andExpect(status().isOk());

        assertThat(count("SELECT COUNT(*) FROM users")).isEqualTo(1);
    }

    @Test
    void anAccountWithTheSameEmailIsLinkedAndKeepsItsData() throws Exception {
        String register = objectMapper.writeValueAsString(
                Map.of("email", "alice@example.com", "password", "secret-pass", "displayName", "Alice"));
        String response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(register))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int aliceId = JsonPath.read(response, "$.user.id");
        googleSays("sub-9", "Alice@Example.com", true, "Alice G");

        google("good-token", "n1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(aliceId))
                .andExpect(jsonPath("$.user.displayName").value("Alice"));

        assertThat(count("SELECT COUNT(*) FROM users")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM users WHERE google_sub = 'sub-9' AND password_hash IS NOT NULL")).isEqualTo(1);
        // the password still works after linking
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@example.com\",\"password\":\"secret-pass\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void anUnverifiedGoogleEmailCannotTakeOverAnAccount() throws Exception {
        String register = objectMapper.writeValueAsString(
                Map.of("email", "alice@example.com", "password", "secret-pass", "displayName", "Alice"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(register))
                .andExpect(status().isCreated());
        googleSays("sub-evil", "alice@example.com", false, "Eve");

        google("good-token", "n1")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_GOOGLE_TOKEN"));

        assertThat(count("SELECT COUNT(*) FROM users WHERE google_sub IS NOT NULL")).isZero();
    }

    @Test
    void aTokenThatDoesNotCheckOutIsRejectedAndCreatesNothing() throws Exception {
        when(verifier.verify(anyString(), anyString())).thenThrow(UnauthorizedException.invalidGoogleToken());

        google("forged", "n1")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_GOOGLE_TOKEN"));

        assertThat(count("SELECT COUNT(*) FROM users")).isZero();
    }

    @Test
    void aGoogleOnlyAccountHasNoPasswordToLogInWith() throws Exception {
        googleSays("sub-1", "newbie@example.com", true, "Newbie");
        google("good-token", "n1").andExpect(status().isOk());

        for (String password : new String[] {"", "not-a-real-password", "secret-pass"}) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("email", "newbie@example.com", "password", password))))
                    .andExpect(status().is4xxClientError())
                    .andExpect(jsonPath("$.token").doesNotExist());
        }
    }

    @Test
    void missingFieldsAreRejected() throws Exception {
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"x\",\"nonce\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anOldOrBrokenBearerTokenDoesNotBlockSigningIn() throws Exception {
        googleSays("sub-1", "newbie@example.com", true, "Newbie");

        mvc.perform(post("/api/auth/google").header("Authorization", "Bearer old.expired.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"good-token\",\"nonce\":\"n1\"}"))
                .andExpect(status().isOk());
    }
}
