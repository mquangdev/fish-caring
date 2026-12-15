package com.fishcaring.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fishcaring.RepositoryTestSupport;
import com.fishcaring.entity.PasswordResetTokenEntity;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class PasswordResetTokenRepositoryTest extends RepositoryTestSupport {

    private static final String HASH_A = "a".repeat(64);
    private static final String HASH_B = "b".repeat(64);

    @Test
    void findsATokenByHashWhileItHasNotExpired() {
        long userId = newUser("a@example.com");
        resetTokens.insert(userId, HASH_A, NOW.plusMinutes(30), NOW);

        PasswordResetTokenEntity token = resetTokens.findUsableByHash(HASH_A, NOW.plusMinutes(29)).orElseThrow();

        assertThat(token.getUserId()).isEqualTo(userId);
        assertThat(token.getTokenHash()).isEqualTo(HASH_A);
        assertThat(token.getExpiresAt()).isEqualTo(NOW.plusMinutes(30));
        assertThat(token.getCreatedAt()).isEqualTo(NOW);
        assertThat(token.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void doesNotFindAnExpiredOrUnknownToken() {
        long userId = newUser("a@example.com");
        resetTokens.insert(userId, HASH_A, NOW.plusMinutes(30), NOW);

        assertThat(resetTokens.findUsableByHash(HASH_A, NOW.plusMinutes(30))).isEmpty();
        assertThat(resetTokens.findUsableByHash(HASH_B, NOW)).isEmpty();
    }

    @Test
    void deleteByIdSucceedsOnlyOnce() {
        long userId = newUser("a@example.com");
        resetTokens.insert(userId, HASH_A, NOW.plusMinutes(30), NOW);
        long id = resetTokens.findUsableByHash(HASH_A, NOW).orElseThrow().getId();

        assertThat(resetTokens.deleteById(id)).isTrue();
        assertThat(resetTokens.deleteById(id)).isFalse();
    }

    @Test
    void deleteByUserIdOnlyTouchesThatUser() {
        long alice = newUser("a@example.com");
        long bob = newUser("b@example.com");
        resetTokens.insert(alice, HASH_A, NOW.plusMinutes(30), NOW);
        resetTokens.insert(bob, HASH_B, NOW.plusMinutes(30), NOW);

        resetTokens.deleteByUserId(alice);

        assertThat(resetTokens.findUsableByHash(HASH_A, NOW)).isEmpty();
        assertThat(resetTokens.findUsableByHash(HASH_B, NOW)).isPresent();
    }

    @Test
    void latestCreatedAtIsEmptyWithoutTokensAndThenTheNewest() {
        long userId = newUser("a@example.com");
        assertThat(resetTokens.findLatestCreatedAt(userId)).isEmpty();

        resetTokens.insert(userId, HASH_A, NOW.plusMinutes(30), NOW);
        resetTokens.insert(userId, HASH_B, NOW.plusMinutes(40), NOW.plusMinutes(10));

        assertThat(resetTokens.findLatestCreatedAt(userId)).contains(NOW.plusMinutes(10));
    }

    @Test
    void deleteExpiredKeepsTheLiveOnes() {
        long userId = newUser("a@example.com");
        resetTokens.insert(userId, HASH_A, NOW.plusMinutes(5), NOW);
        resetTokens.insert(userId, HASH_B, NOW.plusMinutes(60), NOW);

        resetTokens.deleteExpired(NOW.plusMinutes(10));

        assertThat(count("password_reset_tokens")).isEqualTo(1);
        assertThat(resetTokens.findUsableByHash(HASH_B, NOW.plusMinutes(10))).isPresent();
    }

    @Test
    void theSameHashCannotBeStoredTwice() {
        long userId = newUser("a@example.com");
        resetTokens.insert(userId, HASH_A, NOW.plusMinutes(30), NOW);

        assertThatThrownBy(() -> resetTokens.insert(userId, HASH_A, NOW.plusMinutes(30), NOW))
                .isInstanceOf(DuplicateKeyException.class);
    }
}
