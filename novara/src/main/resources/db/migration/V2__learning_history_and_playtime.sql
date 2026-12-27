-- InnoDB indexes foreign keys automatically. No cascading history deletes.
CREATE TABLE stars (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    material_id BIGINT NOT NULL,
    active_question_id BIGINT,
    concept VARCHAR(255) NOT NULL,
    state VARCHAR(25) NOT NULL,
    mastered_at DATETIME(6),
    archived_at DATETIME(6),
    CHECK (state IN ('AVAILABLE', 'LOCKED', 'RETRY_AVAILABLE', 'MASTERED')),
    FOREIGN KEY (material_id) REFERENCES lecture_materials(id)
);

CREATE TABLE questions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    star_id BIGINT NOT NULL,
    kind VARCHAR(15) NOT NULL CHECK (kind IN ('BASE', 'RECOVERY', 'VARIANT')),
    sequence_no INT NOT NULL CHECK (sequence_no >= 1),
    prompt TEXT NOT NULL,
    explanation TEXT NOT NULL,
    source_page INT NOT NULL CHECK (source_page >= 1),
    difficulty INT NOT NULL CHECK (difficulty >= 1),
    UNIQUE (star_id, kind, sequence_no),
    UNIQUE (star_id, id),
    FOREIGN KEY (star_id) REFERENCES stars(id)
);

ALTER TABLE stars ADD CONSTRAINT fk_active_question
    FOREIGN KEY (id, active_question_id) REFERENCES questions(star_id, id);

CREATE TABLE answer_options (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    question_id BIGINT NOT NULL,
    option_text TEXT NOT NULL,
    position INT NOT NULL CHECK (position >= 1),
    is_correct BOOLEAN NOT NULL,
    UNIQUE (question_id, position),
    UNIQUE (question_id, id),
    FOREIGN KEY (question_id) REFERENCES questions(id)
);

CREATE TABLE question_attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    selected_option_id BIGINT NOT NULL,
    request_key VARCHAR(100) NOT NULL,
    is_correct BOOLEAN NOT NULL,
    submitted_at DATETIME(6) NOT NULL,
    UNIQUE (student_id, request_key),
    UNIQUE (student_id, id),
    FOREIGN KEY (student_id) REFERENCES users(id),
    FOREIGN KEY (question_id, selected_option_id) REFERENCES answer_options(question_id, id)
);
CREATE INDEX ix_attempt_history ON question_attempts(student_id, submitted_at);

CREATE TABLE game_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    request_key VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    allocated_seconds INT NOT NULL CHECK (allocated_seconds > 0),
    started_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    closed_at DATETIME(6),
    UNIQUE (student_id, request_key),
    UNIQUE (student_id, id),
    FOREIGN KEY (student_id) REFERENCES users(id)
);
CREATE INDEX ix_session_status ON game_sessions(student_id, status, started_at);

CREATE TABLE playtime_transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    star_id BIGINT,
    attempt_id BIGINT,
    game_session_id BIGINT,
    type VARCHAR(25) NOT NULL,
    seconds_delta INT NOT NULL,
    request_key VARCHAR(100) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE (student_id, request_key),
    UNIQUE (student_id, star_id),
    UNIQUE (attempt_id),
    FOREIGN KEY (student_id) REFERENCES users(id),
    FOREIGN KEY (star_id) REFERENCES stars(id),
    FOREIGN KEY (student_id, attempt_id) REFERENCES question_attempts(student_id, id),
    FOREIGN KEY (student_id, game_session_id) REFERENCES game_sessions(student_id, id),
    CHECK (
        (type = 'REWARD' AND seconds_delta = 10 AND star_id IS NOT NULL
            AND attempt_id IS NOT NULL AND game_session_id IS NULL)
        OR (type = 'DEBIT' AND seconds_delta < 0 AND star_id IS NULL
            AND attempt_id IS NULL AND game_session_id IS NOT NULL)
    )
);
CREATE INDEX ix_ledger_history ON playtime_transactions(student_id, created_at);
