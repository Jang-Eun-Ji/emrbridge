package com.emrbridge.backend.feature.analytics.domain;

/**
 * Lifecycle of a single EMR patient through the Kafka FHIR pipeline.
 */
public enum ConversionStatus {
    /** EMR registered and emr.patient.created published. */
    CREATED,
    /** FHIR JSON produced; fhir.resource.converted published. */
    CONVERTED,
    /** Resource stored on HAPI; fhir.resource.persisted published. */
    PERSISTED,
    /** Any pipeline step failed for this correlation. */
    FAILED
}
