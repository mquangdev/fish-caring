package com.fishcaring.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.fishcaring.RepositoryTestSupport;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FeedbackRepositoryTest extends RepositoryTestSupport {

    private Map<String, Object> row(long id) {
        return jdbc.sql("SELECT user_id, message, created_at, updated_at FROM feedbacks WHERE id = :id")
                .param("id", id).query().singleRow();
    }

    @Test
    void insertStoresTheMessageWithItsAuthorAndTimes() {
        long userId = newUser("a@example.com");

        long id = feedbacks.insert(userId, "Thêm biểu đồ nhiệt độ nước", NOW);

        Map<String, Object> saved = row(id);
        assertThat(((Number) saved.get("user_id")).longValue()).isEqualTo(userId);
        assertThat(saved.get("message")).isEqualTo("Thêm biểu đồ nhiệt độ nước");
        assertThat(((java.sql.Timestamp) saved.get("created_at")).toLocalDateTime()).isEqualTo(NOW);
        assertThat(((java.sql.Timestamp) saved.get("updated_at")).toLocalDateTime()).isEqualTo(NOW);
    }

    @Test
    void theMessageSurvivesTheAccountBeingDeleted() {
        long userId = newUser("a@example.com");
        long id = feedbacks.insert(userId, "Cảm ơn nhà phát triển", NOW);

        jdbc.sql("DELETE FROM users WHERE id = :id").param("id", userId).update();

        Map<String, Object> saved = row(id);
        assertThat(saved.get("user_id")).isNull();
        assertThat(saved.get("message")).isEqualTo("Cảm ơn nhà phát triển");
    }

    @Test
    void everyMessageGetsItsOwnRow() {
        long userId = newUser("a@example.com");

        long first = feedbacks.insert(userId, "Một", NOW);
        long second = feedbacks.insert(userId, "Hai", NOW.plusMinutes(1));

        assertThat(second).isGreaterThan(first);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM feedbacks WHERE user_id = :id").param("id", userId)
                .query(Integer.class).single()).isEqualTo(2);
    }
}
