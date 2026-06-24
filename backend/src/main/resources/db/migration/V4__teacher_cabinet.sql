-- Teacher groups, assignments, and student submissions

CREATE TABLE teacher_groups (
    id              BIGSERIAL PRIMARY KEY,
    teacher_id      BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name            VARCHAR(255) NOT NULL,
    join_code       VARCHAR(16)  NOT NULL UNIQUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE group_members (
    id         BIGSERIAL PRIMARY KEY,
    group_id   BIGINT      NOT NULL REFERENCES teacher_groups (id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    joined_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_group_member UNIQUE (group_id, user_id)
);

CREATE TABLE assignments (
    id          BIGSERIAL PRIMARY KEY,
    teacher_id  BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    group_id    BIGINT       NOT NULL REFERENCES teacher_groups (id) ON DELETE CASCADE,
    title       VARCHAR(255) NOT NULL,
    deadline    DATE,
    status      VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE assignment_subtopics (
    assignment_id BIGINT NOT NULL REFERENCES assignments (id) ON DELETE CASCADE,
    subtopic_id   BIGINT NOT NULL REFERENCES subtopics (id) ON DELETE CASCADE,
    PRIMARY KEY (assignment_id, subtopic_id)
);

CREATE TABLE assignment_submissions (
    id                    BIGSERIAL PRIMARY KEY,
    assignment_id         BIGINT      NOT NULL REFERENCES assignments (id) ON DELETE CASCADE,
    user_id               BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    correct_count         INTEGER     NOT NULL,
    total_count           INTEGER     NOT NULL,
    subtopic_results_json TEXT,
    taken_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_assignment_submission UNIQUE (assignment_id, user_id)
);

CREATE INDEX idx_teacher_groups_teacher ON teacher_groups (teacher_id);
CREATE INDEX idx_group_members_user ON group_members (user_id);
CREATE INDEX idx_assignments_group ON assignments (group_id);
CREATE INDEX idx_assignments_teacher ON assignments (teacher_id);
CREATE INDEX idx_assignment_submissions_assignment ON assignment_submissions (assignment_id);
