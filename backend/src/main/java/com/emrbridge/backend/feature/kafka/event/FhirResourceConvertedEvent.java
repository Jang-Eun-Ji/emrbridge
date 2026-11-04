package com.emrbridge.backend.feature.kafka.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Published after EMR domain data is converted to a FHIR R4 JSON payload.
 * Consumed by the HAPI persist consumer.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FhirResourceConvertedEvent {

    private String correlationId;

    private EmrResourceType resourceType;

    private Long emrResourceId;

    private Long emrPatientId;

    private String syntheaPatientId;

    private String syntheaResourceId;

    /** FHIR R4 resource encoded as JSON. */
    private String fhirJson;

    private Instant occurredAt;
}
