package com.fishcaring.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fishcaring.config.MailProperties;
import com.fishcaring.entity.PasswordResetTokenEntity;
import com.fishcaring.entity.UserEntity;
import com.fishcaring.exception.InvalidResetTokenException;
import com.fishcaring.repository.PasswordResetTokenRepository;
import com.fishcaring.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PasswordResetServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-21T01:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 21, 1, 0);

    @Mock
    private UserRepository users;
    @Mock
    private PasswordResetTokenRepository tokens;
    @Mock
    private MailSender mailSender;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final MailProperties mailProperties =
            new MailProperties("key", "secret", "no-reply@example.com", "Fish Caring",
                    "https://app.example.com/");
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        // the executor runs the send on the calling thread so the test can look at it straight away
        service = new PasswordResetService(users, tokens, passwordEncoder, mailSender, mailProperties,
                Runnable::run, CLOCK);
        when(mailSender.enabled()).thenReturn(true);
    }

    private UserEntity alice() {
        return new UserEntity(7L, "alice@example.com", "hash", "Alice", NOW, NOW);
    }

    // ---- requestReset ----

    @Test
    void emailsALinkWhoseSecretMatchesTheStoredHash() {
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(alice()));
        when(tokens.findLatestCreatedAt(7L)).thenReturn(Optional.empty());

        service.requestReset("  Alice@Example.com ");

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(tokens).insert(eq(7L), hash.capture(), eq(NOW.plusMinutes(30)), eq(NOW));
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailSender).send(eq("alice@example.com"), eq("Alice"), anyString(), anyString(), text.capture());
        String prefix = "https://app.example.com/reset-password?token=";
        String body = text.getValue();
        assertThat(body).contains(prefix);
        String secret = body.substring(body.indexOf(prefix) + prefix.length()).lines().findFirst().orElseThrow();
        assertThat(secret).hasSizeGreaterThanOrEqualTo(40);
        assertThat(PasswordResetService.hash(secret)).isEqualTo(hash.getValue());
        assertThat(hash.getValue()).isNotEqualTo(secret).doesNotContain(secret);
    }

    @Test
    void replacesEarlierLinksAndCleansUpExpiredOnes() {
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(alice()));
        when(tokens.findLatestCreatedAt(7L)).thenReturn(Optional.of(NOW.minusMinutes(5)));

        service.requestReset("alice@example.com");

        verify(tokens).deleteExpired(NOW);
        verify(tokens).deleteByUserId(7L);
        verify(tokens).insert(eq(7L), anyString(), any(), any());
    }

    @Test
    void unknownEmailDoesNothing() {
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        service.requestReset("nobody@example.com");

        verify(tokens, never()).insert(anyLong(), anyString(), any(), any());
        verify(mailSender, never()).send(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void aSecondRequestWithinAMinuteIsIgnored() {
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(alice()));
        when(tokens.findLatestCreatedAt(7L)).thenReturn(Optional.of(NOW.minusSeconds(30)));

        service.requestReset("alice@example.com");

        verify(tokens, never()).insert(anyLong(), anyString(), any(), any());
        verify(mailSender, never()).send(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void doesNothingWhenEmailIsNotConfigured() {
        when(mailSender.enabled()).thenReturn(false);

        service.requestReset("alice@example.com");

        verify(users, never()).findByEmail(anyString());
        verify(tokens, never()).insert(anyLong(), anyString(), any(), any());
    }

    @Test
    void aFailedSendDoesNotFailTheRequest() {
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(alice()));
        when(tokens.findLatestCreatedAt(7L)).thenReturn(Optional.empty());
        doThrow(new IllegalStateException("Mailjet refused the email (HTTP 500)"))
                .when(mailSender).send(anyString(), anyString(), anyString(), anyString(), anyString());

        service.requestReset("alice@example.com");

        verify(tokens).insert(eq(7L), anyString(), any(), any());
    }

    @Test
    void theDisplayNameIsEscapedInTheHtmlBody() {
        UserEntity user = new UserEntity(7L, "alice@example.com", "hash", "<b>Al</b> & \"co\"", NOW, NOW);
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(tokens.findLatestCreatedAt(7L)).thenReturn(Optional.empty());

        service.requestReset("alice@example.com");

        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(mailSender).send(anyString(), anyString(), anyString(), html.capture(), anyString());
        assertThat(html.getValue()).doesNotContain("<b>Al</b>").contains("&lt;b&gt;Al&lt;/b&gt; &amp; &quot;co&quot;");
    }

    // ---- resetPassword ----

    private PasswordResetTokenEntity token(long id, long userId, String secret) {
        return new PasswordResetTokenEntity(id, userId, PasswordResetService.hash(secret), NOW.plusMinutes(10), NOW, NOW);
    }

    @Test
    void aValidLinkSetsTheNewPasswordAndEndsAllLinksOfThatUser() {
        when(tokens.findUsableByHash(PasswordResetService.hash("the-secret"), NOW))
                .thenReturn(Optional.of(token(3L, 7L, "the-secret")));
        when(tokens.deleteById(3L)).thenReturn(true);

        service.resetPassword("the-secret", "brand-new-pass");

        ArgumentCaptor<String> newHash = ArgumentCaptor.forClass(String.class);
        verify(users).updatePasswordHash(eq(7L), newHash.capture(), eq(NOW));
        assertThat(passwordEncoder.matches("brand-new-pass", newHash.getValue())).isTrue();
        verify(tokens).deleteByUserId(7L);
    }

    @Test
    void anUnknownOrExpiredLinkIsRejected() {
        when(tokens.findUsableByHash(anyString(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resetPassword("nope", "brand-new-pass"))
                .isInstanceOf(InvalidResetTokenException.class);

        verify(users, never()).updatePasswordHash(anyLong(), anyString(), any());
    }

    @Test
    void aLinkUsedAMomentAgoByAnotherRequestIsRejected() {
        when(tokens.findUsableByHash(PasswordResetService.hash("the-secret"), NOW))
                .thenReturn(Optional.of(token(3L, 7L, "the-secret")));
        when(tokens.deleteById(3L)).thenReturn(false);

        assertThatThrownBy(() -> service.resetPassword("the-secret", "brand-new-pass"))
                .isInstanceOf(InvalidResetTokenException.class);

        verify(users, never()).updatePasswordHash(anyLong(), anyString(), any());
    }
}
