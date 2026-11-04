package com.emrbridge.backend.feature.kafka.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Published after an EMR clinical row is committed.
 * Consumed by the FHIR conversion consumer (Patient / Encounter / Condition).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmrResourceCreatedEvent {

    /** Correlation id shared across convert → persist → history. */
    private String correlationId;

    private EmrResourceType resourceType;

    /** Primary key of the EMR entity (patient / encounter / condition). */
    private Long emrResourceId;

    /** Owning EMR patient id (for partitioning and history). */
    private Long emrPatientId;

    private String syntheaPatientId;

    /**
     * Natural key when available (patient/encounter synthea id).
     * Conditions use the EMR numeric id as a string.
     */
    private String syntheaResourceId;

    private Instant occurredAt;
}
