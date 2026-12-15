package com.fishcaring.service;

import com.fishcaring.config.MailProperties;
import com.fishcaring.entity.PasswordResetTokenEntity;
import com.fishcaring.entity.UserEntity;
import com.fishcaring.exception.InvalidResetTokenException;
import com.fishcaring.repository.PasswordResetTokenRepository;
import com.fishcaring.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Forgotten password: emails a one-time link, then swaps the password when the link comes back.
 * The secret in the link is random; only its SHA-256 hash is stored.
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    static final Duration TOKEN_TTL = Duration.ofMinutes(30);
    /** A second request inside this gap is ignored, so the form cannot be used to flood one inbox. */
    static final Duration MIN_GAP = Duration.ofMinutes(1);
    private static final int TOKEN_BYTES = 32;

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final MailSender mailSender;
    private final MailProperties mailProperties;
    private final Executor mailExecutor;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens,
                                PasswordEncoder passwordEncoder, MailSender mailSender,
                                MailProperties mailProperties, @Qualifier("mailExecutor") Executor mailExecutor,
                                Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.mailProperties = mailProperties;
        this.mailExecutor = mailExecutor;
        this.clock = clock;
    }

    /**
     * Sends a reset link when the email belongs to an account. Returns the same way in every case
     * (unknown email, too soon after the last request, email switched off), so the caller learns nothing.
     */
    @Transactional
    public void requestReset(String rawEmail) {
        if (!mailSender.enabled()) {
            log.warn("Password reset requested but email is not configured; nothing was sent");
            return;
        }
        Optional<UserEntity> found = users.findByEmail(AuthService.normalizeEmail(rawEmail));
        if (found.isEmpty()) {
            return;
        }
        UserEntity user = found.get();
        LocalDateTime now = LocalDateTime.now(clock);
        Optional<LocalDateTime> last = tokens.findLatestCreatedAt(user.getId());
        if (last.isPresent() && last.get().plus(MIN_GAP).isAfter(now)) {
            return;
        }
        tokens.deleteExpired(now);
        tokens.deleteByUserId(user.getId()); // only the newest link works
        String secret = newSecret();
        tokens.insert(user.getId(), hash(secret), now.plus(TOKEN_TTL), now);
        String link = mailProperties.appUrl() + "/reset-password?token=" + secret;
        afterCommit(() -> mailExecutor.execute(() -> deliver(user, link)));
    }

    /** Replaces the password for the link's owner and ends every outstanding link of that user. */
    @Transactional
    public void resetPassword(String secret, String newPassword) {
        LocalDateTime now = LocalDateTime.now(clock);
        PasswordResetTokenEntity token = tokens.findUsableByHash(hash(secret), now)
                .orElseThrow(InvalidResetTokenException::new);
        if (!tokens.deleteById(token.getId())) {
            throw new InvalidResetTokenException(); // the same link was used a moment ago
        }
        users.updatePasswordHash(token.getUserId(), passwordEncoder.encode(newPassword), now);
        tokens.deleteByUserId(token.getUserId());
    }


    private void deliver(UserEntity user, String link) {
        try {
            mailSender.send(user.getEmail(), user.getDisplayName(), "Đặt lại mật khẩu Fish Caring",
                    htmlBody(user.getDisplayName(), link), textBody(user.getDisplayName(), link));
        } catch (RuntimeException e) {
            // the link is not logged: it is a credential
            log.error("Could not send a password reset email: {}", e.getMessage());
        }
    }

    private static String textBody(String name, String link) {
        return "Xin chào " + name + ",\n\n"
                + "Bạn vừa yêu cầu đặt lại mật khẩu Fish Caring. Mở liên kết dưới đây để chọn mật khẩu mới "
                + "(liên kết dùng được một lần, hết hạn sau " + TOKEN_TTL.toMinutes() + " phút):\n\n"
                + link + "\n\n"
                + "Nếu không phải bạn yêu cầu, hãy bỏ qua email này, mật khẩu của bạn vẫn như cũ.\n";
    }

    private static String htmlBody(String name, String link) {
        return "<p>Xin chào " + escape(name) + ",</p>"
                + "<p>Bạn vừa yêu cầu đặt lại mật khẩu Fish Caring. Bấm nút dưới đây để chọn mật khẩu mới "
                + "(liên kết dùng được một lần, hết hạn sau " + TOKEN_TTL.toMinutes() + " phút).</p>"
                + "<p><a href=\"" + escape(link) + "\" style=\"display:inline-block;padding:12px 20px;"
                + "background:#0b6bcb;color:#ffffff;text-decoration:none;border-radius:10px;font-weight:600\">"
                + "Đặt lại mật khẩu</a></p>"
                + "<p>Nếu nút không bấm được, hãy dán liên kết này vào trình duyệt:<br>" + escape(link) + "</p>"
                + "<p>Nếu không phải bạn yêu cầu, hãy bỏ qua email này, mật khẩu của bạn vẫn như cũ.</p>";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private String newSecret() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is missing", e);
        }
    }

    /** Runs the action once the surrounding transaction commits (at once when there is none). */
    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
