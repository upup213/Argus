CREATE TABLE IF NOT EXISTS asset_revision (
    revision bigserial PRIMARY KEY,
    environment varchar(64) NOT NULL,
    id varchar(64) NOT NULL,
    changed_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    actor text NOT NULL,
    previous jsonb,
    body jsonb NOT NULL
);
CREATE INDEX IF NOT EXISTS asset_history ON asset_revision(environment,id,revision DESC);

CREATE TABLE IF NOT EXISTS asset_candidate (
    id uuid PRIMARY KEY,
    environment varchar(64) NOT NULL,
    source varchar(200) NOT NULL,
    actor text NOT NULL,
    submitted_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    expected bigint NOT NULL CHECK (expected >= 0),
    body jsonb NOT NULL,
    decision text NOT NULL DEFAULT 'PENDING' CHECK (decision IN ('PENDING','APPROVED','REJECTED')),
    reviewer text,
    reviewed_at timestamptz,
    applied_revision bigint
);
CREATE INDEX IF NOT EXISTS asset_candidates_environment ON asset_candidate(environment,submitted_at DESC);

CREATE TABLE IF NOT EXISTS asset_error_dictionary (
    asset_revision bigint PRIMARY KEY REFERENCES asset_revision(revision),
    imported_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    actor text NOT NULL,
    body jsonb NOT NULL
);

CREATE TABLE IF NOT EXISTS asset_error_candidate (
    id uuid PRIMARY KEY,
    asset_revision bigint NOT NULL REFERENCES asset_revision(revision),
    fingerprint char(64) NOT NULL,
    artifact_sha256 char(64) NOT NULL,
    body jsonb NOT NULL,
    submitter text NOT NULL,
    submitted_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    decision text NOT NULL DEFAULT 'PENDING' CHECK (decision IN ('PENDING','APPROVED','REJECTED')),
    reviewer text,
    reviewed_at timestamptz,
    UNIQUE (asset_revision, fingerprint)
);

CREATE TABLE IF NOT EXISTS asset_error_revocation (
    asset_revision bigint PRIMARY KEY REFERENCES asset_error_dictionary(asset_revision),
    actor text NOT NULL,
    reason text NOT NULL,
    revoked_at timestamptz NOT NULL DEFAULT clock_timestamp()
);

CREATE TABLE IF NOT EXISTS knowledge_manual (
    environment varchar(64) NOT NULL,
    id varchar(64) NOT NULL,
    generation bigint NOT NULL DEFAULT 0,
    active_version bigint,
    PRIMARY KEY (environment,id)
);

CREATE TABLE IF NOT EXISTS knowledge_manual_version (
    version bigserial PRIMARY KEY,
    environment varchar(64) NOT NULL,
    id varchar(64) NOT NULL,
    title text NOT NULL,
    markdown text NOT NULL,
    actor text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    FOREIGN KEY (environment,id) REFERENCES knowledge_manual(environment,id)
);

CREATE TABLE IF NOT EXISTS knowledge_manual_audit (
    environment varchar(64) NOT NULL,
    id varchar(64) NOT NULL,
    generation bigint NOT NULL,
    previous_version bigint,
    active_version bigint,
    actor text NOT NULL,
    changed_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (environment,id,generation),
    FOREIGN KEY (environment,id) REFERENCES knowledge_manual(environment,id)
);

CREATE TABLE IF NOT EXISTS knowledge_manual_git_source (
    version bigint PRIMARY KEY REFERENCES knowledge_manual_version(version),
    repository varchar(128) NOT NULL,
    commit_sha varchar(64) NOT NULL CHECK (commit_sha ~ '^([0-9a-f]{40}|[0-9a-f]{64})$'),
    path varchar(512) NOT NULL
);

CREATE TABLE IF NOT EXISTS knowledge_manual_chunk (
    version bigint NOT NULL REFERENCES knowledge_manual_version(version),
    ordinal integer NOT NULL,
    content text NOT NULL,
    PRIMARY KEY (version,ordinal)
);

CREATE TABLE IF NOT EXISTS knowledge_manual_vector (
    version bigint NOT NULL,
    ordinal integer NOT NULL,
    index_key varchar(220) NOT NULL,
    embedding bytea NOT NULL CHECK (octet_length(embedding) BETWEEN 4 AND 8192
        AND octet_length(embedding) % 4 = 0),
    PRIMARY KEY (version,ordinal),
    FOREIGN KEY (version,ordinal) REFERENCES knowledge_manual_chunk(version,ordinal) ON DELETE CASCADE
);

-- Each decision is scoped to a single authenticated conversation and an immutable preview.
CREATE TABLE IF NOT EXISTS web_registry_disable (
    id uuid PRIMARY KEY,
    actor text NOT NULL,
    session_id text NOT NULL,
    focus_version text NOT NULL,
    environment text NOT NULL,
    deployment text NOT NULL,
    expected_revision bigint NOT NULL,
    impact jsonb NOT NULL,
    preview_trace text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    expires_at timestamptz NOT NULL DEFAULT clock_timestamp() + interval '10 minutes',
    decision text,
    decision_trace text,
    decided_at timestamptz,
    applied_revision bigint REFERENCES asset_revision(revision)
);
