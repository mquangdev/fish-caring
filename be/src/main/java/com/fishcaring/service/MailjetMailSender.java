package com.fishcaring.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.ObjectMapper;

/** {@link MailSender} over the Mailjet Send API v3.1 ({@code POST /v3.1/send}, HTTP basic auth). */
public class MailjetMailSender implements MailSender {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    private final String baseUrl;
    private final String authorization;
    private final String senderEmail;
    private final String senderName;
    private final ObjectMapper objectMapper;

    public MailjetMailSender(String baseUrl, String apiKey, String secretKey, String senderEmail,
                             String senderName, ObjectMapper objectMapper) {
        this.baseUrl = baseUrl;
        this.authorization = "Basic " + Base64.getEncoder()
                .encodeToString((apiKey + ":" + secretKey).getBytes(StandardCharsets.UTF_8));
        this.senderEmail = senderEmail;
        this.senderName = senderName;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public void send(String toEmail, String toName, String subject, String htmlBody, String textBody) {
        Map<String, Object> message = Map.of(
                "From", Map.of("Email", senderEmail, "Name", senderName),
                "To", List.of(Map.of("Email", toEmail, "Name", toName)),
                "Subject", subject,
                "HTMLPart", htmlBody,
                "TextPart", textBody);
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/v3.1/send"))
                .timeout(REQUEST_TIMEOUT)
                .header("Authorization", authorization)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        objectMapper.writeValueAsString(Map.of("Messages", List.of(message)))))
                .build();
        try {
            int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status / 100 != 2) {
                // never include the request: it holds the recipient address and the reset link
                throw new IllegalStateException("Mailjet refused the email (HTTP " + status + ")");
            }
        } catch (IOException e) {
            throw new IllegalStateException("Mailjet unreachable: " + e.getClass().getSimpleName(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Sending the email was interrupted", e);
        }
    }
}
