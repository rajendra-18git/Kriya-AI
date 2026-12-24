-- TaskPilot AI — Initial PostgreSQL Schema
-- All exact timestamps are stored in UTC (TIMESTAMPTZ).

CREATE TABLE users (
    id                  UUID         PRIMARY KEY,
    name                VARCHAR(120) NOT NULL,
    email               VARCHAR(255) NOT NULL UNIQUE,
    password_hash       VARCHAR(255) NOT NULL,
    timezone            VARCHAR(64)  NOT NULL DEFAULT 'Asia/Kolkata',
    preferred_language  VARCHAR(16)  NOT NULL DEFAULT 'en-IN',
    working_hours_start TIME         NOT NULL DEFAULT '09:00:00',
    working_hours_end   TIME         NOT NULL DEFAULT '18:00:00',
    break_minutes       INTEGER      NOT NULL DEFAULT 10
                            CHECK (break_minutes BETWEEN 0 AND 60),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_users_working_hours CHECK (working_hours_end > working_hours_start)
);

CREATE TABLE tasks (
    id                         UUID         PRIMARY KEY,
    user_id                    UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title                      VARCHAR(200) NOT NULL,
    description                TEXT,
    priority                   VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM'
                                   CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),
    status                     VARCHAR(24)  NOT NULL DEFAULT 'TODO'
                                   CHECK (status IN ('TODO', 'IN_PROGRESS', 'COMPLETED')),
    deadline                   TIMESTAMPTZ,
    preferred_date             DATE,
    preferred_time_window      VARCHAR(16)  NOT NULL DEFAULT 'ANY'
                                   CHECK (preferred_time_window IN ('MORNING', 'AFTERNOON', 'EVENING', 'ANY')),
    estimated_duration_minutes INTEGER      NOT NULL DEFAULT 30
                                   CHECK (estimated_duration_minutes BETWEEN 5 AND 480),
    duration_ai_estimated      BOOLEAN      NOT NULL DEFAULT FALSE,
    priority_ai_estimated      BOOLEAN      NOT NULL DEFAULT FALSE,
    source                     VARCHAR(24)  NOT NULL DEFAULT 'MANUAL'
                                   CHECK (source IN ('MANUAL', 'AI_TEXT', 'AI_VOICE')),
    completed_at               TIMESTAMPTZ,
    created_at                 TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at                 TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_tasks_user_status ON tasks(user_id, status);
CREATE INDEX idx_tasks_user_preferred_date ON tasks(user_id, preferred_date);
CREATE INDEX idx_tasks_user_priority ON tasks(user_id, priority);
CREATE INDEX idx_tasks_user_deadline ON tasks(user_id, deadline) WHERE deadline IS NOT NULL;

CREATE TABLE subtasks (
    id            UUID         PRIMARY KEY,
    task_id       UUID         NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    title         VARCHAR(200) NOT NULL,
    completed     BOOLEAN      NOT NULL DEFAULT FALSE,
    display_order INTEGER      NOT NULL DEFAULT 0 CHECK (display_order >= 0),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_subtasks_task_order ON subtasks(task_id, display_order);

CREATE TABLE schedule_blocks (
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    task_id    UUID        NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    start_time TIMESTAMPTZ NOT NULL,
    end_time   TIMESTAMPTZ NOT NULL,
    status     VARCHAR(24) NOT NULL DEFAULT 'PLANNED'
                   CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED', 'MISSED', 'CANCELLED')),
    version    INTEGER     NOT NULL DEFAULT 1 CHECK (version >= 1),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_schedule_blocks_range CHECK (end_time > start_time)
);

CREATE INDEX idx_schedule_blocks_user_time ON schedule_blocks(user_id, start_time, end_time);
CREATE INDEX idx_schedule_blocks_task_id ON schedule_blocks(task_id);

CREATE TABLE ai_usage (
    id                     UUID           PRIMARY KEY,
    user_id                UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    operation              VARCHAR(32)    NOT NULL
                               CHECK (operation IN ('STT_TRANSCRIBE', 'LLM_EXTRACT', 'TTS_BRIEFING')),
    model                  VARCHAR(64)    NOT NULL,
    input_tokens           INTEGER        NOT NULL DEFAULT 0 CHECK (input_tokens >= 0),
    output_tokens          INTEGER        NOT NULL DEFAULT 0 CHECK (output_tokens >= 0),
    audio_duration_seconds NUMERIC(8, 2)  NOT NULL DEFAULT 0 CHECK (audio_duration_seconds >= 0),
    estimated_cost         NUMERIC(10, 6) NOT NULL DEFAULT 0 CHECK (estimated_cost >= 0),
    created_at             TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ai_usage_user_created ON ai_usage(user_id, created_at DESC);

CREATE TABLE briefing_cache (
    id            UUID         PRIMARY KEY,
    user_id       UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    briefing_date DATE         NOT NULL,
    language      VARCHAR(16)  NOT NULL,
    content_hash  VARCHAR(64)  NOT NULL,
    script_text   TEXT         NOT NULL,
    file_path     VARCHAR(512) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, briefing_date, language, content_hash)
);
