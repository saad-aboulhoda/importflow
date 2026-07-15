CREATE TABLE users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp()
);

CREATE TABLE products (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    sku VARCHAR(100) NOT NULL CHECK (length(btrim(sku)) > 0),
    name VARCHAR(255) NOT NULL CHECK (length(btrim(name)) > 0),
    price NUMERIC(12,2) NOT NULL CHECK (price >= 0),
    stock INTEGER NOT NULL CHECK (stock >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    UNIQUE (user_id, sku)
);
CREATE INDEX products_owner_id_idx ON products (user_id, id DESC);

CREATE TABLE import_jobs (
    id UUID PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    original_filename VARCHAR(255) NOT NULL,
    storage_key VARCHAR(100) NOT NULL UNIQUE,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','RUNNING','COMPLETED','FAILED')),
    last_record BIGINT NOT NULL DEFAULT 0 CHECK (last_record >= 0),
    processed_count BIGINT NOT NULL DEFAULT 0 CHECK (processed_count >= 0),
    valid_count BIGINT NOT NULL DEFAULT 0 CHECK (valid_count >= 0),
    invalid_count BIGINT NOT NULL DEFAULT 0 CHECK (invalid_count >= 0),
    attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    claim_token UUID,
    lease_expires_at TIMESTAMPTZ,
    failure_summary VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    started_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    completed_at TIMESTAMPTZ,
    CHECK (processed_count = valid_count + invalid_count),
    CHECK (last_record = processed_count),
    CHECK ((status = 'RUNNING') = (claim_token IS NOT NULL AND lease_expires_at IS NOT NULL)),
    CHECK (status = 'RUNNING' OR (claim_token IS NULL AND lease_expires_at IS NULL))
);
CREATE INDEX import_jobs_owner_created_idx ON import_jobs (user_id, created_at DESC, id DESC);
CREATE INDEX import_jobs_pending_idx ON import_jobs (created_at, id) WHERE status = 'PENDING';
CREATE INDEX import_jobs_expired_idx ON import_jobs (lease_expires_at, id) WHERE status = 'RUNNING';

CREATE TABLE import_errors (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_id UUID NOT NULL REFERENCES import_jobs(id),
    record_number BIGINT NOT NULL CHECK (record_number > 0),
    sku_excerpt VARCHAR(100) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    UNIQUE (job_id, record_number)
);
