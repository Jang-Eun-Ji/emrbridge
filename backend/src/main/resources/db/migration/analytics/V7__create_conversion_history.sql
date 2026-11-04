-- Per-patient EMR → FHIR → HAPI conversion/persist history for the Kafka pipeline.
CREATE TABLE IF NOT EXISTS conversion_history (
    id                  BIGSERIAL PRIMARY KEY,
    correlation_id      VARCHAR(64)  NOT NULL UNIQUE,
    emr_patient_id      BIGINT       NOT NULL,
    synthea_patient_id  VARCHAR(100),
    resource_type       VARCHAR(50)  NOT NULL DEFAULT 'Patient',
    status              VARCHAR(32)  NOT NULL,
    fhir_resource_id    VARCHAR(100),
    error_message       VARCHAR(1000),
    created_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    converted_at        TIMESTAMP,
    persisted_at        TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_conversion_history_status ON conversion_history (status);
CREATE INDEX IF NOT EXISTS idx_conversion_history_emr_patient ON conversion_history (emr_patient_id);
CREATE INDEX IF NOT EXISTS idx_conversion_history_updated_at ON conversion_history (updated_at DESC);
