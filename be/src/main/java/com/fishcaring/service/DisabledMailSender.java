package com.fishcaring.service;

/** Used when no email provider is configured. */
public class DisabledMailSender implements MailSender {

    @Override
    public boolean enabled() {
        return false;
    }

    @Override
    public void send(String toEmail, String toName, String subject, String htmlBody, String textBody) {
        throw new IllegalStateException("Email is not configured");
    }
}
