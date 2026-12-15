package com.fishcaring.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** SQL for the {@code password_reset_tokens} table. Parameters are named (:name) and bound by the repository. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PasswordResetTokenSql {

    public static final String INSERT = """
            INSERT INTO password_reset_tokens (user_id, token_hash, expires_at, created_at, updated_at)
            VALUES (:userId, :tokenHash, :expiresAt, :now, :now)
            """;

    public static final String FIND_USABLE_BY_HASH = """
            SELECT id, user_id, token_hash, expires_at, created_at, updated_at
            FROM password_reset_tokens
            WHERE token_hash = :tokenHash AND expires_at > :now
            """;

    public static final String FIND_LATEST_CREATED_AT_BY_USER_ID = """
            SELECT MAX(created_at)
            FROM password_reset_tokens
            WHERE user_id = :userId
            """;

    public static final String DELETE_BY_ID = """
            DELETE FROM password_reset_tokens
            WHERE id = :id
            """;

    public static final String DELETE_BY_USER_ID = """
            DELETE FROM password_reset_tokens
            WHERE user_id = :userId
            """;

    public static final String DELETE_EXPIRED = """
            DELETE FROM password_reset_tokens
            WHERE expires_at <= :now
            """;
}
