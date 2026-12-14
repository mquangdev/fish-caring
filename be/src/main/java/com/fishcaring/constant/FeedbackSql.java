package com.fishcaring.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** SQL for the {@code feedbacks} table. Parameters are named (:name) and bound by the repository. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class FeedbackSql {

    public static final String INSERT = """
            INSERT INTO feedbacks (user_id, message, created_at, updated_at)
            VALUES (:userId, :message, :now, :now)
            """;
}
