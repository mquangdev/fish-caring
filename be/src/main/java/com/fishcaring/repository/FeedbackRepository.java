package com.fishcaring.repository;

import com.fishcaring.constant.FeedbackSql;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class FeedbackRepository {

    private final JdbcClient jdbc;

    public FeedbackRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public long insert(long userId, String message, LocalDateTime now) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.sql(FeedbackSql.INSERT)
                .param("userId", userId)
                .param("message", message)
                .param("now", now)
                .update(keys);
        return keys.getKey().longValue();
    }
}
