-- Messages users send to the developer from the app. They are only written by the app and read by the
-- developer straight from the database; the author is kept for context and kept (user_id becomes NULL)
-- if the account is ever deleted.
CREATE TABLE feedbacks (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    user_id    BIGINT        NULL,
    message    VARCHAR(2000) NOT NULL,
    created_at DATETIME(3)   NOT NULL,
    updated_at DATETIME(3)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_feedbacks_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_feedbacks_created ON feedbacks (created_at);
