package com.fishcaring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for sending email through Mailjet (password reset links). Leave everything empty to turn
 * email off: the app still runs, and asking for a reset link just does nothing. Otherwise the API key,
 * the secret key, the sender address and the public web address of the app are all required, so a half-set
 * configuration stops the app at startup instead of failing when a user needs it.
 */
@ConfigurationProperties("app.mail")
public record MailProperties(String mailjetApiKey, String mailjetSecretKey, String senderEmail,
                             String senderName, String appUrl) {

    public MailProperties {
        boolean none = isBlank(mailjetApiKey) && isBlank(mailjetSecretKey) && isBlank(senderEmail) && isBlank(appUrl);
        if (!none) {
            if (isBlank(mailjetApiKey) || isBlank(mailjetSecretKey) || isBlank(senderEmail) || isBlank(appUrl)) {
                throw new IllegalStateException(
                        "Email needs MAILJET_API_KEY, MAILJET_SECRET_KEY, MAIL_SENDER_EMAIL and APP_URL together.");
            }
            appUrl = appUrl.trim().replaceAll("/+$", "");
            if (!appUrl.startsWith("https://") && !appUrl.startsWith("http://")) {
                throw new IllegalStateException("APP_URL must start with https:// (or http:// for local use).");
            }
            if (!senderEmail.contains("@")) {
                throw new IllegalStateException("MAIL_SENDER_EMAIL must be an email address.");
            }
        }
        if (isBlank(senderName)) {
            senderName = "Fish Caring";
        }
    }

    public boolean configured() {
        return !isBlank(mailjetApiKey);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
