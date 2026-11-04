-- Track which EMR row (patient/encounter/condition) a Kafka pipeline run refers to.
ALTER TABLE conversion_history
    ADD COLUMN IF NOT EXISTS emr_resource_id BIGINT;

UPDATE conversion_history
SET emr_resource_id = emr_patient_id
WHERE emr_resource_id IS NULL
  AND resource_type = 'Patient';

CREATE INDEX IF NOT EXISTS idx_conversion_history_emr_resource
    ON conversion_history (resource_type, emr_resource_id);
