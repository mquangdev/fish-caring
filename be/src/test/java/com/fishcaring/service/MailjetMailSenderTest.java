package com.fishcaring.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The sender against a small HTTP server that plays Mailjet. */
class MailjetMailSenderTest {

    private HttpServer server;
    private final AtomicReference<com.sun.net.httpserver.Headers> seenHeaders = new AtomicReference<>();
    private final AtomicReference<String> seenBody = new AtomicReference<>();
    private final AtomicReference<String> seenMethodAndPath = new AtomicReference<>();
    private volatile int answer = 200;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            seenHeaders.set(exchange.getRequestHeaders());
            seenBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            seenMethodAndPath.set(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            exchange.sendResponseHeaders(answer, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private MailjetMailSender sender() {
        return new MailjetMailSender("http://127.0.0.1:" + server.getAddress().getPort(), "api-key", "secret-key",
                "no-reply@example.com", "Fish Caring", JsonMapper.builder().build());
    }

    @Test
    void isEnabled() {
        assertThat(sender().enabled()).isTrue();
    }

    @Test
    void postsAnEmailWithBasicAuth() {
        sender().send("an@example.com", "An Nguyen", "Chủ đề", "<p>Xin chào</p>", "Xin chào");

        assertThat(seenMethodAndPath.get()).isEqualTo("POST /v3.1/send");
        assertThat(seenHeaders.get().getFirst("authorization")).isEqualTo("Basic "
                + java.util.Base64.getEncoder().encodeToString("api-key:secret-key".getBytes(StandardCharsets.UTF_8)));
        assertThat(seenHeaders.get().getFirst("content-type")).isEqualTo("application/json");
        JsonNode body = JsonMapper.builder().build().readTree(seenBody.get()).get("Messages").get(0);
        assertThat(body.get("From").get("Email").asText()).isEqualTo("no-reply@example.com");
        assertThat(body.get("From").get("Name").asText()).isEqualTo("Fish Caring");
        assertThat(body.get("To").get(0).get("Email").asText()).isEqualTo("an@example.com");
        assertThat(body.get("To").get(0).get("Name").asText()).isEqualTo("An Nguyen");
        assertThat(body.get("Subject").asText()).isEqualTo("Chủ đề");
        assertThat(body.get("HTMLPart").asText()).isEqualTo("<p>Xin chào</p>");
        assertThat(body.get("TextPart").asText()).isEqualTo("Xin chào");
    }

    @Test
    void aRefusalThrowsWithoutLeakingTheRecipientOrTheKey() {
        answer = 401;

        assertThatThrownBy(() -> sender().send("an@example.com", "An", "s", "<p>h</p>", "t"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("401")
                .hasMessageNotContaining("an@example.com")
                .hasMessageNotContaining("secret-key")
                .hasMessageNotContaining("api-key");
    }

    @Test
    void anUnreachableServerThrows() {
        MailjetMailSender dead = new MailjetMailSender("http://127.0.0.1:1", "k", "s", "no-reply@example.com", "Fish Caring",
                JsonMapper.builder().build());

        assertThatThrownBy(() -> dead.send("an@example.com", "An", "s", "<p>h</p>", "t"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("unreachable");
    }
}
