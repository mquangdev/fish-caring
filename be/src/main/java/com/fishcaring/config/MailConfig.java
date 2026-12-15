package com.fishcaring.config;

import com.fishcaring.service.DisabledMailSender;
import com.fishcaring.service.MailSender;
import com.fishcaring.service.MailjetMailSender;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/** Email wiring: Mailjet when configured, otherwise a sender that is switched off. */
@Configuration
public class MailConfig {

    private static final String MAILJET_URL = "https://api.mailjet.com";

    @Bean
    public MailSender mailSender(MailProperties props, ObjectMapper objectMapper) {
        if (!props.configured()) {
            return new DisabledMailSender();
        }
        return new MailjetMailSender(MAILJET_URL, props.mailjetApiKey(), props.mailjetSecretKey(), props.senderEmail(),
                props.senderName(), objectMapper);
    }

    /**
     * Sends emails off the request thread, so a request for a reset link takes the same time whether or
     * not the address belongs to an account.
     */
    @Bean(name = "mailExecutor", destroyMethod = "close")
    public ExecutorService mailExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
