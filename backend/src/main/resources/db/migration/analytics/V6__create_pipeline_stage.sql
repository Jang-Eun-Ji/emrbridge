-- Pipeline stage status for the Data Pipeline UI.
-- Frontend reads only Analytics DB; EMR/FHIR jobs write their last-run here after success.
CREATE TABLE IF NOT EXISTS pipeline_stage (
    stage_key    VARCHAR(32) PRIMARY KEY,
    status       VARCHAR(20) NOT NULL DEFAULT 'idle',
    record_count BIGINT,
    last_run_at  TIMESTAMP,
    message      VARCHAR(500),
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO pipeline_stage (stage_key, status, message) VALUES
    ('emr', 'idle', 'Not run yet'),
    ('fhir', 'idle', 'Not run yet'),
    ('analytics', 'idle', 'Not run yet')
ON CONFLICT (stage_key) DO NOTHING;
