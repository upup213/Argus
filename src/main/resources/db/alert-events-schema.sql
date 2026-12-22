CREATE TABLE IF NOT EXISTS alert_events (
    id UUID PRIMARY KEY,
    event_key CHAR(64) NOT NULL UNIQUE,
    fingerprint VARCHAR(255) NOT NULL,
    alert_name VARCHAR(255) NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('firing', 'resolved')),
    severity VARCHAR(32),
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ,
    labels JSONB NOT NULL DEFAULT '{}'::jsonb,
    annotations JSONB NOT NULL DEFAULT '{}'::jsonb,
    generator_url TEXT,
    alert_value TEXT,
    correlation_key CHAR(64),
    correlation_trusted BOOLEAN NOT NULL DEFAULT FALSE,
    repeat_count INTEGER NOT NULL DEFAULT 1 CHECK (repeat_count > 0),
    analysis_status VARCHAR(16) NOT NULL DEFAULT 'pending'
        CHECK (analysis_status IN ('pending', 'running', 'retry', 'succeeded', 'dead', 'skipped')),
    analysis_attempts INTEGER NOT NULL DEFAULT 0 CHECK (analysis_attempts >= 0),
    next_attempt_at TIMESTAMPTZ,
    processing_started_at TIMESTAMPTZ,
    analysis_report TEXT,
    analysis_error VARCHAR(1024),
    first_received_at TIMESTAMPTZ NOT NULL,
    last_received_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS analysis_status VARCHAR(16) NOT NULL DEFAULT 'pending';
ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS analysis_attempts INTEGER NOT NULL DEFAULT 0;
ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS next_attempt_at TIMESTAMPTZ;
ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS processing_started_at TIMESTAMPTZ;
ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS analysis_report TEXT;
ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS analysis_error VARCHAR(1024);
ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS correlation_key CHAR(64);
ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS correlation_trusted BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS analysis_leader UUID;
ALTER TABLE alert_events ADD COLUMN IF NOT EXISTS available_at TIMESTAMPTZ;
CREATE INDEX IF NOT EXISTS alert_correlation_pending ON alert_events(correlation_key, starts_at)
    WHERE analysis_status='pending' AND correlation_trusted;
CREATE INDEX IF NOT EXISTS alert_running_leader ON alert_events(analysis_leader)
    WHERE analysis_status='running';

CREATE INDEX IF NOT EXISTS idx_alert_events_status_last_received
    ON alert_events (status, last_received_at DESC);
CREATE INDEX IF NOT EXISTS idx_alert_events_alert_name_started
    ON alert_events (alert_name, starts_at DESC);
CREATE INDEX IF NOT EXISTS idx_alert_events_analysis_queue
    ON alert_events (analysis_status, next_attempt_at, created_at);

CREATE TABLE IF NOT EXISTS alert_trace_steps (
    sequence_id BIGSERIAL PRIMARY KEY,
    event_id UUID NOT NULL REFERENCES alert_events(id) ON DELETE CASCADE,
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    attempt INTEGER NOT NULL,
    round_no INTEGER NOT NULL,
    stage TEXT NOT NULL,
    outcome TEXT NOT NULL,
    elapsed_ms BIGINT NOT NULL,
    detail TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_alert_steps_event ON alert_trace_steps(event_id, sequence_id);

CREATE TABLE IF NOT EXISTS incident_members (
    event_id UUID PRIMARY KEY REFERENCES alert_events(id),
    root_id UUID NOT NULL REFERENCES alert_events(id),
    CHECK (event_id <> root_id)
);
ALTER TABLE incident_members ADD COLUMN IF NOT EXISTS automatic BOOLEAN NOT NULL DEFAULT FALSE;
CREATE INDEX IF NOT EXISTS incident_root_idx ON incident_members(root_id);

CREATE TABLE IF NOT EXISTS incident_history (
    root_id UUID NOT NULL REFERENCES alert_events(id),
    version INTEGER NOT NULL CHECK (version > 0),
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    actor TEXT NOT NULL,
    reason TEXT NOT NULL,
    action TEXT NOT NULL CHECK (action IN ('CONFIRM','CORRECT','REVOKE','MERGE','SPLIT')),
    member_id UUID REFERENCES alert_events(id),
    error_code TEXT,
    cause TEXT,
    applies_when TEXT,
    remedy TEXT,
    verification TEXT,
    PRIMARY KEY(root_id, version)
);

ALTER TABLE incident_history
    DROP CONSTRAINT IF EXISTS incident_history_action_check,
    ADD CONSTRAINT incident_history_action_check
    CHECK (action IN ('CONFIRM','CORRECT','REVOKE','MERGE','SPLIT','AUTO_GROUP')) NOT VALID;
ALTER TABLE incident_history VALIDATE CONSTRAINT incident_history_action_check;
CREATE INDEX IF NOT EXISTS incident_history_member_idx ON incident_history(member_id);

CREATE OR REPLACE VIEW incident_scope AS
SELECT e.id, e.starts_at, e.alert_name,
       coalesce(nullif(trim(labels->>'service'),''), nullif(trim(labels->>'job'),'')) AS service,
       coalesce(nullif(trim(labels->>'environment'),''), nullif(trim(labels->>'env'),'')) AS environment,
       lower(trim(coalesce(labels->>'drill','false'))) <> 'false'
           OR lower(trim(coalesce(annotations->>'drill','false'))) <> 'false' AS drill,
       coalesce(m.root_id,e.id) AS root_id
FROM alert_events e LEFT JOIN incident_members m ON m.event_id=e.id;

CREATE TABLE IF NOT EXISTS feishu_channels (
    chat_id TEXT PRIMARY KEY,
    enabled_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS alert_events_received ON alert_events(first_received_at);
CREATE TABLE IF NOT EXISTS feishu_outbox (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    chat_id TEXT NOT NULL,
    event_id UUID REFERENCES alert_events(id) ON DELETE CASCADE,
    kind TEXT NOT NULL,
    dedup TEXT NOT NULL,
    reply TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    due TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    attempts INTEGER NOT NULL DEFAULT 0,
    sent_at TIMESTAMPTZ,
    UNIQUE(chat_id,dedup)
);
CREATE INDEX IF NOT EXISTS feishu_due ON feishu_outbox(chat_id,due) WHERE sent_at IS NULL;
CREATE TABLE IF NOT EXISTS feishu_actions (
    message_id TEXT PRIMARY KEY,
    actor TEXT NOT NULL,
    event_id UUID,
    command TEXT NOT NULL,
    outcome TEXT NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp()
);

CREATE TABLE IF NOT EXISTS workspace_policy (
    category text NOT NULL,
    subject text NOT NULL,
    revision bigint NOT NULL,
    payload jsonb NOT NULL,
    actor text NOT NULL,
    changed_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY(category,subject,revision)
);

CREATE TABLE IF NOT EXISTS workspace_proposal (
    id uuid PRIMARY KEY,
    environment text NOT NULL,
    event_id uuid NOT NULL REFERENCES alert_events(id),
    author text NOT NULL,
    body jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    decision text NOT NULL DEFAULT 'PENDING',
    reviewer text,
    decided_at timestamptz
);
CREATE INDEX IF NOT EXISTS workspace_pending ON workspace_proposal(environment,created_at) WHERE decision='PENDING';

CREATE TABLE IF NOT EXISTS web_investigation_wait (
    question_id uuid PRIMARY KEY,
    task_id uuid NOT NULL UNIQUE,
    revision integer NOT NULL,
    actor text NOT NULL,
    session_id text NOT NULL,
    environment text NOT NULL,
    expires_at timestamptz NOT NULL,
    state jsonb NOT NULL
);
CREATE INDEX IF NOT EXISTS web_wait_expiry ON web_investigation_wait(expires_at);
