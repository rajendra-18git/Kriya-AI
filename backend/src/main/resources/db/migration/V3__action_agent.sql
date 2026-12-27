-- Kriya AI — Action Agent Schema Additions (Phase A)
-- Extends tasks with execution classification and adds agent_executions table.

ALTER TABLE tasks
    ADD COLUMN execution_type VARCHAR(24) NOT NULL DEFAULT 'HUMAN_ONLY'
        CHECK (execution_type IN ('HUMAN_ONLY', 'AI_EXECUTABLE', 'HYBRID')),
    ADD COLUMN action_type VARCHAR(32) NOT NULL DEFAULT 'NONE'
        CHECK (action_type IN (
            'NONE',
            'DRAFT_EMAIL',
            'DRAFT_DOCUMENT',
            'SUMMARIZE_TEXT',
            'BREAK_DOWN_TASK',
            'CREATE_CALENDAR_EVENT',
            'CREATE_STUDY_GUIDE'
        )),
    ADD COLUMN execution_reason VARCHAR(500);

ALTER TABLE ai_usage
    DROP CONSTRAINT IF EXISTS ai_usage_operation_check;

ALTER TABLE ai_usage
    ADD CONSTRAINT ai_usage_operation_check
        CHECK (operation IN ('STT_TRANSCRIBE', 'LLM_EXTRACT', 'TTS_BRIEFING', 'LLM_CLASSIFY', 'LLM_AGENT'));

CREATE TABLE agent_executions (
    id               UUID        PRIMARY KEY,
    user_id          UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    task_id          UUID        REFERENCES tasks(id) ON DELETE SET NULL,
    action_type      VARCHAR(32) NOT NULL
                         CHECK (action_type IN (
                             'DRAFT_EMAIL',
                             'DRAFT_DOCUMENT',
                             'SUMMARIZE_TEXT',
                             'BREAK_DOWN_TASK',
                             'CREATE_CALENDAR_EVENT',
                             'CREATE_STUDY_GUIDE'
                         )),
    status           VARCHAR(24) NOT NULL DEFAULT 'PENDING'
                         CHECK (status IN (
                             'PENDING',
                             'NEEDS_INPUT',
                             'RUNNING',
                             'AWAITING_APPROVAL',
                             'APPROVED',
                             'FAILED',
                             'CANCELLED'
                         )),
    request_text     TEXT,
    input_parameters JSONB       NOT NULL DEFAULT '{}'::jsonb,
    output_content   JSONB,
    missing_fields   JSONB       NOT NULL DEFAULT '[]'::jsonb,
    error_message    TEXT,
    dedup_key        VARCHAR(64),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    started_at       TIMESTAMPTZ,
    completed_at     TIMESTAMPTZ,
    approved_at      TIMESTAMPTZ,
    version          INTEGER     NOT NULL DEFAULT 1 CHECK (version >= 1)
);

CREATE INDEX idx_agent_executions_user_created ON agent_executions(user_id, created_at DESC);
CREATE INDEX idx_agent_executions_user_status ON agent_executions(user_id, status);
CREATE INDEX idx_agent_executions_task_id ON agent_executions(task_id);
CREATE INDEX idx_agent_executions_dedup ON agent_executions(user_id, dedup_key, created_at DESC);
