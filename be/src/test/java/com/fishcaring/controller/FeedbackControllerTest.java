package com.fishcaring.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Full stack on H2 with the real migrations. Rolls back each test. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FeedbackControllerTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private ObjectMapper objectMapper;

    private String register(String email, String name) throws Exception {
        String body = objectMapper.writeValueAsString(
                Map.of("email", email, "password", "secret-pass", "displayName", name));
        String response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }

    private ResultActions send(String token, Object body) throws Exception {
        var request = post("/api/feedback").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (token != null) {
            request = request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request);
    }

    private List<Map<String, Object>> rows() {
        return jdbc.sql("SELECT user_id, message FROM feedbacks ORDER BY id").query().listOfRows();
    }

    @Test
    void aLoggedInUserSendsAMessageAndItIsKeptWithTheirId() throws Exception {
        String alice = register("alice@example.com", "Alice");
        long aliceId = jdbc.sql("SELECT id FROM users WHERE email = 'alice@example.com'").query(Long.class).single();

        send(alice, Map.of("message", "  Mong có thêm biểu đồ nhiệt độ  ")).andExpect(status().isCreated());

        assertThat(rows()).hasSize(1);
        assertThat(((Number) rows().get(0).get("user_id")).longValue()).isEqualTo(aliceId);
        assertThat(rows().get(0).get("message")).isEqualTo("Mong có thêm biểu đồ nhiệt độ");
    }

    @Test
    void eachUsersMessageIsKeptWithItsOwnAuthor() throws Exception {
        String alice = register("alice@example.com", "Alice");
        String bob = register("bob@example.com", "Bob");

        send(alice, Map.of("message", "Của Alice")).andExpect(status().isCreated());
        send(bob, Map.of("message", "Của Bob")).andExpect(status().isCreated());

        long bobId = jdbc.sql("SELECT id FROM users WHERE email = 'bob@example.com'").query(Long.class).single();
        assertThat(rows()).hasSize(2);
        assertThat(((Number) rows().get(1).get("user_id")).longValue()).isEqualTo(bobId);
        assertThat(rows().get(1).get("message")).isEqualTo("Của Bob");
    }

    @Test
    void aMissingOrBlankMessageIsRejected() throws Exception {
        String alice = register("alice@example.com", "Alice");

        send(alice, Map.of("message", "   ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.message").exists());
        send(alice, Map.of()).andExpect(status().isBadRequest());
        assertThat(rows()).isEmpty();
    }

    @Test
    void aMessageOverTheLimitIsRejectedAndOneAtTheLimitIsKept() throws Exception {
        String alice = register("alice@example.com", "Alice");

        send(alice, Map.of("message", "a".repeat(2001))).andExpect(status().isBadRequest());
        send(alice, Map.of("message", "a".repeat(2000))).andExpect(status().isCreated());

        assertThat(rows()).hasSize(1);
    }

    @Test
    void sendingNeedsALogin() throws Exception {
        send(null, Map.of("message", "Xin chào")).andExpect(status().isUnauthorized());
        send("old.expired.token", Map.of("message", "Xin chào")).andExpect(status().isUnauthorized());
        assertThat(rows()).isEmpty();
    }
}
