package com.fishcaring.service;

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
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserMapper userMapper;
    private final Clock clock;
    private final GoogleTokenVerifier googleVerifier;
    /** Compared against when the email is unknown, so both login failures take a similar time. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
                       UserMapper userMapper, Clock clock, GoogleTokenVerifier googleVerifier) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
        this.clock = clock;
        this.googleVerifier = googleVerifier;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (users.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        long id;
        try {
            id = users.insert(email, passwordEncoder.encode(request.getPassword()),
                    request.getDisplayName().trim(), LocalDateTime.now(clock));
        } catch (DuplicateKeyException e) {
            // two requests registered the same email at the same time
            throw new ConflictException("Email is already registered");
        }
        UserEntity user = users.findById(id).orElseThrow();
        return new AuthResponse(jwtService.issueToken(id), userMapper.toResponse(user));
    }

    public AuthResponse login(LoginRequest request) {
        Optional<UserEntity> found = users.findByEmail(normalizeEmail(request.getEmail()));
        // an account that only signs in with Google has no password, so no password can ever match it
        boolean hasPassword = found.map(user -> user.getPasswordHash() != null).orElse(false);
        String hash = hasPassword ? found.get().getPasswordHash() : dummyHash;
        boolean passwordMatches = passwordEncoder.matches(request.getPassword(), hash);
        if (!hasPassword || !passwordMatches) {
            throw UnauthorizedException.invalidCredentials();
        }
        UserEntity user = found.get();
        return new AuthResponse(jwtService.issueToken(user.getId()), userMapper.toResponse(user));
    }

    /**
     * Signs in with a Google ID token. A person already linked to Google signs in; otherwise an account with
     * the same (Google-verified) email is linked, or a new password-less account is created.
     */
    @Transactional
    public AuthResponse loginWithGoogle(GoogleLoginRequest request) {
        if (!googleVerifier.isConfigured()) {
            throw new NotFoundException("Google sign-in is not configured");
        }
        GoogleIdentity identity = googleVerifier.verify(request.getIdToken(), request.getNonce());
        if (!Boolean.TRUE.equals(identity.getEmailVerified())) {
            // an unverified email must never be used to take over an existing account
            throw UnauthorizedException.invalidGoogleToken();
        }
        LocalDateTime now = LocalDateTime.now(clock);
        String email = normalizeEmail(identity.getEmail());

        UserEntity user = users.findByGoogleSub(identity.getSub()).orElse(null);
        if (user == null) {
            user = users.findByEmail(email).orElse(null);
            if (user != null) {
                if (user.getGoogleSub() != null) {
                    // the email belongs to an account linked to a different Google person
                    throw UnauthorizedException.invalidGoogleToken();
                }
                users.linkGoogle(user.getId(), identity.getSub(), now);
            } else {
                user = createGoogleUser(email, identity, now);
            }
        }
        return new AuthResponse(jwtService.issueToken(user.getId()), userMapper.toResponse(user));
    }

    private UserEntity createGoogleUser(String email, GoogleIdentity identity, LocalDateTime now) {
        try {
            long id = users.insertGoogle(email, displayNameFor(identity, email), identity.getSub(), now);
            return users.findById(id).orElseThrow();
        } catch (DuplicateKeyException e) {
            // two requests created the same account at the same time
            throw new ConflictException("Email is already registered");
        }
    }

    /** The Google name, or the part of the email before "@", cut to the 100 characters a name may have. */
    static String displayNameFor(GoogleIdentity identity, String email) {
        String name = identity.getName() == null ? "" : identity.getName().trim();
        if (name.isEmpty()) {
            name = email.substring(0, email.indexOf('@') > 0 ? email.indexOf('@') : email.length());
        }
        return name.length() > 100 ? name.substring(0, 100) : name;
    }

    /** Issues a new token for a user whose current token was already accepted by the security filter. */
    public AuthResponse refresh(long userId) {
        UserEntity user = users.findById(userId).orElseThrow(UnauthorizedException::unauthorized);
        return new AuthResponse(jwtService.issueToken(user.getId()), userMapper.toResponse(user));
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
