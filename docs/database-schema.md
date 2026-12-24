# TaskPilot AI — Database Schema & ER Diagram

All exact timestamps are stored in UTC (`TIMESTAMPTZ`) and converted to the user's timezone (`Asia/Kolkata` default) at the API/UI boundary.

## 1. ER Diagram

```mermaid
erDiagram
    USERS ||--o{ TASKS : owns
    USERS ||--o{ SCHEDULE_BLOCKS : has
    USERS ||--o{ AI_USAGE : incurs
    USERS ||--o{ BRIEFING_CACHE : caches
    TASKS ||--o{ SUBTASKS : contains
    TASKS ||--o{ SCHEDULE_BLOCKS : scheduled_in

    USERS {
        uuid id PK
        varchar name
        varchar email UK
        varchar password_hash
        varchar timezone
        varchar preferred_language
        time working_hours_start
        time working_hours_end
        int break_minutes
        timestamptz created_at
    }

    TASKS {
        uuid id PK
        uuid user_id FK
        varchar title
        text description
        varchar priority
        varchar status
        timestamptz deadline
        date preferred_date
        varchar preferred_time_window
        int estimated_duration_minutes
        boolean duration_ai_estimated
        boolean priority_ai_estimated
        varchar source
        timestamptz completed_at
        timestamptz created_at
        timestamptz updated_at
    }

    SUBTASKS {
        uuid id PK
        uuid task_id FK
        varchar title
        boolean completed
        int display_order
    }

    SCHEDULE_BLOCKS {
        uuid id PK
        uuid user_id FK
        uuid task_id FK
        timestamptz start_time
        timestamptz end_time
        varchar status
        int version
        timestamptz created_at
        timestamptz updated_at
    }

    AI_USAGE {
        uuid id PK
        uuid user_id FK
        varchar operation
        varchar model
        int input_tokens
        int output_tokens
        numeric audio_duration_seconds
        numeric estimated_cost
        timestamptz created_at
    }

    BRIEFING_CACHE {
        uuid id PK
        uuid user_id FK
        date briefing_date
        varchar language
        varchar content_hash
        text script_text
        varchar file_path
        timestamptz created_at
    }
```

## 2. PostgreSQL DDL (`V1__init_schema.sql`)

```sql
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Users
CREATE TABLE users (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(120) NOT NULL,
    email               VARCHAR(255) NOT NULL UNIQUE,
    password_hash       VARCHAR(255) NOT NULL,
    timezone            VARCHAR(64)  NOT NULL DEFAULT 'Asia/Kolkata',
    preferred_language  VARCHAR(16)  NOT NULL DEFAULT 'en-IN',
    working_hours_start TIME         NOT NULL DEFAULT '09:00:00',
    working_hours_end   TIME         NOT NULL DEFAULT '18:00:00',
    break_minutes       INTEGER      NOT NULL DEFAULT 10 CHECK (break_minutes BETWEEN 0 AND 60),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- 2. Tasks
CREATE TABLE tasks (
    id                         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                    UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title                      VARCHAR(200) NOT NULL,
    description                TEXT,
    priority                   VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM'
                                   CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW')),
    status                     VARCHAR(24)  NOT NULL DEFAULT 'TODO'
                                   CHECK (status IN ('TODO', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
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
CREATE INDEX idx_tasks_user_deadline ON tasks(user_id, deadline) WHERE deadline IS NOT NULL;

-- 3. Subtasks
CREATE TABLE subtasks (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id       UUID         NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    title         VARCHAR(200) NOT NULL,
    completed     BOOLEAN      NOT NULL DEFAULT FALSE,
    display_order INTEGER      NOT NULL DEFAULT 0 CHECK (display_order >= 0)
);

CREATE INDEX idx_subtasks_task_order ON subtasks(task_id, display_order);

-- 4. Schedule Blocks
CREATE TABLE schedule_blocks (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    task_id    UUID        NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    start_time TIMESTAMPTZ NOT NULL,
    end_time   TIMESTAMPTZ NOT NULL,
    status     VARCHAR(24) NOT NULL DEFAULT 'PLANNED'
                   CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED', 'MISSED', 'CANCELLED')),
    version    INTEGER     NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (end_time > start_time)
);

CREATE INDEX idx_schedule_blocks_user_time ON schedule_blocks(user_id, start_time, end_time);
CREATE INDEX idx_schedule_blocks_task_id ON schedule_blocks(task_id);

-- 5. AI Usage
CREATE TABLE ai_usage (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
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

-- 6. Briefing Audio Cache (reduces repeated Sarvam TTS calls)
CREATE TABLE briefing_cache (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    briefing_date DATE        NOT NULL,
    language      VARCHAR(16) NOT NULL,
    content_hash  VARCHAR(64) NOT NULL,
    script_text   TEXT        NOT NULL,
    file_path     VARCHAR(512) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, briefing_date, language, content_hash)
);
```

## 3. Overdue Rule

A task is **overdue** strictly when:
- `deadline IS NOT NULL`
- `deadline < NOW()` (UTC)
- `status NOT IN ('COMPLETED', 'CANCELLED')`

Missed `schedule_blocks` do **not** mark a task overdue; they surface as **reschedule suggestions**.
