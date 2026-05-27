-- Mejora 2 — Back-and-forth admin↔provider (1 round)
-- Adds an inline "one-question-one-response" conversation between an admin and the provider of a
-- reported product. No separate messages table: the report itself carries the round.

ALTER TABLE reports ADD COLUMN admin_question VARCHAR(2000);
ALTER TABLE reports ADD COLUMN admin_question_at TIMESTAMP;
ALTER TABLE reports ADD COLUMN admin_question_by_user_id BIGINT
    REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE reports ADD COLUMN provider_response VARCHAR(2000);
ALTER TABLE reports ADD COLUMN provider_response_at TIMESTAMP;

-- A response without a preceding question is meaningless: enforce the implication.
ALTER TABLE reports
    ADD CONSTRAINT chk_reports_response_requires_question
    CHECK (provider_response IS NULL OR admin_question IS NOT NULL);

-- Speeds up the "awaiting response" lookup used by the provider's inbox.
CREATE INDEX idx_reports_admin_question_at ON reports (admin_question_at);
