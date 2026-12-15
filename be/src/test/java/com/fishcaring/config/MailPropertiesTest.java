package com.fishcaring.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MailPropertiesTest {

    @Test
    void noSettingsMeansEmailIsOff() {
        MailProperties props = new MailProperties("", "", "", "", "");

        assertThat(props.configured()).isFalse();
        assertThat(props.senderName()).isEqualTo("Fish Caring");
    }

    @Test
    void fullSettingsAreAcceptedAndTheAppUrlLosesItsTrailingSlash() {
        MailProperties props = new MailProperties("key", "secret", "no-reply@example.com", "Fish Caring",
                "https://app.example.com/");

        assertThat(props.configured()).isTrue();
        assertThat(props.appUrl()).isEqualTo("https://app.example.com");
    }

    @Test
    void partialSettingsStopTheApp() {
        assertThatThrownBy(() -> new MailProperties("key", "", "", "", ""))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("together");
        assertThatThrownBy(() -> new MailProperties("", "", "no-reply@example.com", "", "https://a.example"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MailProperties("key", "", "no-reply@example.com", "", "https://a.example"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("MAILJET_SECRET_KEY");
    }

    @Test
    void rejectsABadAppUrlAndASenderThatIsNotAnEmail() {
        assertThatThrownBy(() -> new MailProperties("key", "secret", "no-reply@example.com", "", "app.example.com"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("APP_URL");
        assertThatThrownBy(() -> new MailProperties("key", "secret", "nobody", "", "https://app.example.com"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("MAIL_SENDER_EMAIL");
    }
}
