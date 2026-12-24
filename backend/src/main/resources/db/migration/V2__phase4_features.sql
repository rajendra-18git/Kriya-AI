-- TaskPilot AI — Phase 4 Schema Additions
-- Focus sessions, remaining task duration, briefing model cache key, reschedule audit trail

ALTER TABLE tasks
    ADD COLUMN remaining_duration_minutes INTEGER;

UPDATE tasks
SET remaining_duration_minutes = estimated_duration_minutes
WHERE remaining_duration_minutes IS NULL;

ALTER TABLE briefing_cache
    ADD COLUMN model VARCHAR(64) NOT NULL DEFAULT 'bulbul:v4-flash';

ALTER TABLE briefing_cache
    DROP CONSTRAINT IF EXISTS briefing_cache_user_id_briefing_date_language_content_hash_key;

ALTER TABLE briefing_cache
    ADD CONSTRAINT uq_briefing_cache_key
        UNIQUE (user_id, briefing_date, language, model, content_hash);

CREATE TABLE focus_sessions (
    id                       UUID        PRIMARY KEY,
    user_id                  UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    task_id                  UUID        NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    planned_duration_minutes INTEGER     NOT NULL CHECK (planned_duration_minutes BETWEEN 1 AND 240),
    actual_focus_seconds     INTEGER     NOT NULL DEFAULT 0 CHECK (actual_focus_seconds >= 0),
    status                   VARCHAR(24) NOT NULL DEFAULT 'ACTIVE'
                                 CHECK (status IN ('ACTIVE', 'PAUSED', 'COMPLETED')),
    started_at               TIMESTAMPTZ NOT NULL,
    last_resumed_at          TIMESTAMPTZ,
    ended_at                 TIMESTAMPTZ,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_focus_sessions_user_status ON focus_sessions(user_id, status);
CREATE INDEX idx_focus_sessions_task_id ON focus_sessions(task_id);

CREATE TABLE reschedule_decisions (
    id             UUID        PRIMARY KEY,
    user_id        UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    block_id       UUID        NOT NULL REFERENCES schedule_blocks(id) ON DELETE CASCADE,
    task_id        UUID        NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    action         VARCHAR(16) NOT NULL CHECK (action IN ('ACCEPT', 'EDIT', 'REJECT')),
    previous_start TIMESTAMPTZ NOT NULL,
    previous_end   TIMESTAMPTZ NOT NULL,
    proposed_start TIMESTAMPTZ,
    proposed_end   TIMESTAMPTZ,
    reason         TEXT,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_reschedule_decisions_user_block ON reschedule_decisions(user_id, block_id);
