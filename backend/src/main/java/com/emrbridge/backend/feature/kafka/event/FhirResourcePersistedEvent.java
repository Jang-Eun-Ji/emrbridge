package com.emrbridge.backend.feature.kafka.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Published after a FHIR resource is created/matched on the HAPI server.
 * Consumed by the conversion-history / pipeline status consumer.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FhirResourcePersistedEvent {

    private String correlationId;

    private EmrResourceType resourceType;

    private Long emrResourceId;

    private Long emrPatientId;

    private String syntheaPatientId;

    private String fhirResourceId;

    private Instant occurredAt;
}
