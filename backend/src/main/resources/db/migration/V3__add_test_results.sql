-- V3__add_test_results.sql
-- Таблица для хранения результатов тестирования учеников

CREATE TABLE IF NOT EXISTS test_results (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    correct_count  INTEGER       NOT NULL,
    total_count    INTEGER       NOT NULL,
    subtopic_ids   VARCHAR(1000) NOT NULL,
    subtopic_label TEXT,
    taken_at       TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_test_results_user_taken
    ON test_results (user_id, taken_at DESC);
