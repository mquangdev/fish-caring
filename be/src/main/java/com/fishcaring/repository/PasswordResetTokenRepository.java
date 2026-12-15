package com.fishcaring.repository;

import com.fishcaring.constant.PasswordResetTokenSql;
import com.fishcaring.entity.PasswordResetTokenEntity;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PasswordResetTokenRepository {

    private static final RowMapper<PasswordResetTokenEntity> MAPPER = (rs, rowNum) -> new PasswordResetTokenEntity(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("token_hash"),
            rs.getObject("expires_at", LocalDateTime.class),
            rs.getObject("created_at", LocalDateTime.class),
            rs.getObject("updated_at", LocalDateTime.class));

    private final JdbcClient jdbc;

    public PasswordResetTokenRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(long userId, String tokenHash, LocalDateTime expiresAt, LocalDateTime now) {
        jdbc.sql(PasswordResetTokenSql.INSERT)
                .param("userId", userId)
                .param("tokenHash", tokenHash)
                .param("expiresAt", expiresAt)
                .param("now", now)
                .update();
    }

    /** The token with this hash, only while it has not expired. */
    public Optional<PasswordResetTokenEntity> findUsableByHash(String tokenHash, LocalDateTime now) {
        return jdbc.sql(PasswordResetTokenSql.FIND_USABLE_BY_HASH)
                .param("tokenHash", tokenHash)
                .param("now", now)
                .query(MAPPER)
                .optional();
    }

    /** When the user last asked for a link; empty when there is none on record. */
    public Optional<LocalDateTime> findLatestCreatedAt(long userId) {
        return jdbc.sql(PasswordResetTokenSql.FIND_LATEST_CREATED_AT_BY_USER_ID)
                .param("userId", userId)
                .query(LocalDateTime.class)
                .optional();
    }

    /** Returns true when this call removed the row, so only one of two racing uses can win. */
    public boolean deleteById(long id) {
        return jdbc.sql(PasswordResetTokenSql.DELETE_BY_ID).param("id", id).update() > 0;
    }

    public void deleteByUserId(long userId) {
        jdbc.sql(PasswordResetTokenSql.DELETE_BY_USER_ID).param("userId", userId).update();
    }

    public void deleteExpired(LocalDateTime now) {
        jdbc.sql(PasswordResetTokenSql.DELETE_EXPIRED).param("now", now).update();
    }
}
