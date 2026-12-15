package com.fishcaring.service;

/** Sends one transactional email. */
public interface MailSender {

    /** False when no email provider is configured; {@link #send} must not be called then. */
    boolean enabled();

    /** Sends the message or throws when the provider cannot be reached or refuses it. */
    void send(String toEmail, String toName, String subject, String htmlBody, String textBody);
}
