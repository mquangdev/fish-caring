package com.fishcaring.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fishcaring.dto.AuthResponse;
import com.fishcaring.dto.GoogleLoginRequest;
import com.fishcaring.dto.LoginRequest;
import com.fishcaring.dto.RegisterRequest;
import com.fishcaring.entity.UserEntity;
import com.fishcaring.exception.ConflictException;
import com.fishcaring.exception.NotFoundException;
import com.fishcaring.exception.UnauthorizedException;
import com.fishcaring.mapper.UserMapper;
import com.fishcaring.object.GoogleIdentity;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-21T01:00:00Z"), ZoneOffset.UTC);

    @Mock
    private UserRepository users;
    @Mock
    private JwtService jwtService;
    @Mock
    private GoogleTokenVerifier googleVerifier;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, passwordEncoder, jwtService, new UserMapper(), CLOCK, googleVerifier);
        when(jwtService.issueToken(anyLong())).thenReturn("signed-token");
        when(googleVerifier.isConfigured()).thenReturn(true);
    }

    private UserEntity user(long id, String email, String rawPassword) {
        LocalDateTime now = LocalDateTime.of(2026, 11, 21, 8, 0);
        return new UserEntity(id, email, passwordEncoder.encode(rawPassword), null, "Alice", now, now);
    }

    @Test
    void registerHashesPasswordNormalizesEmailAndReturnsToken() {
        when(users.existsByEmail("alice@example.com")).thenReturn(false);
        when(users.insert(anyString(), anyString(), anyString(), any())).thenReturn(7L);
        when(users.findById(7L)).thenReturn(Optional.of(user(7L, "alice@example.com", "secret-pass")));

        AuthResponse response = service.register(
                new RegisterRequest("  Alice@Example.COM ", "secret-pass", "  Alice  "));

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(users).insert(eq("alice@example.com"), hash.capture(), eq("Alice"), any(LocalDateTime.class));
        assertThat(hash.getValue()).isNotEqualTo("secret-pass");
        assertThat(passwordEncoder.matches("secret-pass", hash.getValue())).isTrue();
        assertThat(response.getToken()).isEqualTo("signed-token");
        assertThat(response.getUser().getEmail()).isEqualTo("alice@example.com");
    }

    @Test
    void registerUsesTheClockForTimestamps() {
        when(users.insert(anyString(), anyString(), anyString(), any())).thenReturn(7L);
        when(users.findById(7L)).thenReturn(Optional.of(user(7L, "a@example.com", "secret-pass")));

        service.register(new RegisterRequest("a@example.com", "secret-pass", "A"));

        verify(users).insert(anyString(), anyString(), anyString(), eq(LocalDateTime.of(2026, 11, 21, 1, 0)));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("ALICE@example.com", "secret-pass", "Alice")))
                .isInstanceOf(ConflictException.class);
        verify(users, never()).insert(anyString(), anyString(), anyString(), any());
    }

    @Test
    void registerMapsRaceOnUniqueEmailToConflict() {
        when(users.existsByEmail(anyString())).thenReturn(false);
        when(users.insert(anyString(), anyString(), anyString(), any())).thenThrow(new DuplicateKeyException("dup"));

        assertThatThrownBy(() -> service.register(new RegisterRequest("a@example.com", "secret-pass", "A")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void loginSucceedsWithCorrectPassword() {
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(user(7L, "alice@example.com", "secret-pass")));

        AuthResponse response = service.login(new LoginRequest("Alice@Example.com", "secret-pass"));

        assertThat(response.getToken()).isEqualTo("signed-token");
        assertThat(response.getUser().getId()).isEqualTo(7L);
    }

    @Test
    void refreshIssuesANewTokenForTheSameUser() {
        when(users.findById(7L)).thenReturn(Optional.of(user(7L, "alice@example.com", "secret-pass")));

        AuthResponse response = service.refresh(7L);

        assertThat(response.getToken()).isEqualTo("signed-token");
        assertThat(response.getUser().getId()).isEqualTo(7L);
    }

    @Test
    void refreshFailsWhenTheUserNoLongerExists() {
        when(users.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refresh(7L)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void wrongPasswordAndUnknownEmailFailWithTheSameError() {
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(user(7L, "alice@example.com", "secret-pass")));
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        UnauthorizedException wrongPassword = catchUnauthorized(new LoginRequest("alice@example.com", "bad-password"));
        UnauthorizedException unknownEmail = catchUnauthorized(new LoginRequest("nobody@example.com", "secret-pass"));

        assertThat(wrongPassword.getCode()).isEqualTo(UnauthorizedException.INVALID_CREDENTIALS);
        assertThat(unknownEmail.getCode()).isEqualTo(wrongPassword.getCode());
        assertThat(unknownEmail.getMessage()).isEqualTo(wrongPassword.getMessage());
    }

    private UnauthorizedException catchUnauthorized(LoginRequest request) {
        try {
            service.login(request);
        } catch (UnauthorizedException e) {
            return e;
        }
        throw new AssertionError("Expected UnauthorizedException");
    }

    // ---- Google sign-in ----

    private static final GoogleLoginRequest GOOGLE_REQUEST = new GoogleLoginRequest("id-token", "nonce-1");

    private void googleSaysIs(String sub, String email, boolean verified, String name) {
        when(googleVerifier.verify("id-token", "nonce-1")).thenReturn(new GoogleIdentity(sub, email, verified, name));
    }

    private UserEntity googleUser(long id, String email, String sub) {
        LocalDateTime now = LocalDateTime.of(2026, 11, 21, 8, 0);
        return new UserEntity(id, email, null, sub, "Google Alice", now, now);
    }

    @Test
    void googleSignInCreatesAPasswordlessAccountForANewPerson() {
        googleSaysIs("sub-1", "Alice@Example.com", true, "  Alice Nguyen ");
        when(users.findByGoogleSub("sub-1")).thenReturn(Optional.empty());
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.empty());
        when(users.insertGoogle(eq("alice@example.com"), eq("Alice Nguyen"), eq("sub-1"), any())).thenReturn(9L);
        when(users.findById(9L)).thenReturn(Optional.of(googleUser(9L, "alice@example.com", "sub-1")));

        AuthResponse response = service.loginWithGoogle(GOOGLE_REQUEST);

        assertThat(response.getToken()).isEqualTo("signed-token");
        assertThat(response.getUser().getId()).isEqualTo(9L);
        verify(users, never()).linkGoogle(anyLong(), anyString(), any());
    }

    @Test
    void googleSignInSignsAPersonAlreadyLinkedBackIn() {
        googleSaysIs("sub-1", "alice@example.com", true, "Alice");
        when(users.findByGoogleSub("sub-1")).thenReturn(Optional.of(googleUser(7L, "alice@example.com", "sub-1")));

        AuthResponse response = service.loginWithGoogle(GOOGLE_REQUEST);

        assertThat(response.getUser().getId()).isEqualTo(7L);
        verify(users, never()).insertGoogle(anyString(), anyString(), anyString(), any());
        verify(users, never()).linkGoogle(anyLong(), anyString(), any());
    }

    @Test
    void googleSignInLinksTheAccountWithTheSameVerifiedEmail() {
        googleSaysIs("sub-1", "alice@example.com", true, "Alice");
        when(users.findByGoogleSub("sub-1")).thenReturn(Optional.empty());
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(user(7L, "alice@example.com", "secret-pass")));

        AuthResponse response = service.loginWithGoogle(GOOGLE_REQUEST);

        assertThat(response.getUser().getId()).isEqualTo(7L);
        verify(users).linkGoogle(eq(7L), eq("sub-1"), any());
        verify(users, never()).insertGoogle(anyString(), anyString(), anyString(), any());
    }

    @Test
    void googleSignInNeverTakesOverAnAccountOnAnUnverifiedEmail() {
        googleSaysIs("sub-1", "alice@example.com", false, "Alice");

        assertThatThrownBy(() -> service.loginWithGoogle(GOOGLE_REQUEST))
                .isInstanceOfSatisfying(UnauthorizedException.class,
                        e -> assertThat(e.getCode()).isEqualTo("INVALID_GOOGLE_TOKEN"));
        verify(users, never()).linkGoogle(anyLong(), anyString(), any());
        verify(users, never()).insertGoogle(anyString(), anyString(), anyString(), any());
    }

    @Test
    void googleSignInRefusesAnEmailThatBelongsToAnotherGooglePerson() {
        googleSaysIs("sub-2", "alice@example.com", true, "Someone else");
        when(users.findByGoogleSub("sub-2")).thenReturn(Optional.empty());
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(googleUser(7L, "alice@example.com", "sub-1")));

        assertThatThrownBy(() -> service.loginWithGoogle(GOOGLE_REQUEST)).isInstanceOf(UnauthorizedException.class);
        verify(users, never()).linkGoogle(anyLong(), anyString(), any());
    }

    @Test
    void googleSignInIsNotFoundWhenItIsNotConfigured() {
        when(googleVerifier.isConfigured()).thenReturn(false);

        assertThatThrownBy(() -> service.loginWithGoogle(GOOGLE_REQUEST)).isInstanceOf(NotFoundException.class);
        verify(googleVerifier, never()).verify(anyString(), anyString());
    }

    @Test
    void googleSignInMapsARaceOnTheSameEmailToConflict() {
        googleSaysIs("sub-1", "alice@example.com", true, "Alice");
        when(users.findByGoogleSub("sub-1")).thenReturn(Optional.empty());
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.empty());
        when(users.insertGoogle(anyString(), anyString(), anyString(), any())).thenThrow(new DuplicateKeyException("dup"));

        assertThatThrownBy(() -> service.loginWithGoogle(GOOGLE_REQUEST)).isInstanceOf(ConflictException.class);
    }

    @Test
    void anAccountWithoutAPasswordCannotLogInWithOne() {
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(googleUser(7L, "alice@example.com", "sub-1")));

        // including the placeholder password used to keep timing equal for unknown emails
        assertThatThrownBy(() -> service.login(new LoginRequest("alice@example.com", "not-a-real-password")))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.login(new LoginRequest("alice@example.com", "")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void theDisplayNameFallsBackToTheEmailAndIsCutTo100Characters() {
        assertThat(AuthService.displayNameFor(new GoogleIdentity("s", "a@b.c", true, null), "alice@example.com"))
                .isEqualTo("alice");
        assertThat(AuthService.displayNameFor(new GoogleIdentity("s", "a@b.c", true, "   "), "alice@example.com"))
                .isEqualTo("alice");
        assertThat(AuthService.displayNameFor(new GoogleIdentity("s", "a@b.c", true, "x".repeat(150)), "a@b.c"))
                .hasSize(100);
    }
}
