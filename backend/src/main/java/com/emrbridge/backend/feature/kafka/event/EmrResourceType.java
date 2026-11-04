package com.emrbridge.backend.feature.kafka.event;

/**
 * EMR resources that flow through Kafka → FHIR conversion → HAPI persist.
 * Topic name convention: {@code emr.<lowercase-enum>.created}
 */
public enum EmrResourceType {
    Organization,
    Practitioner,
    Patient,
    Encounter,
    Condition,
    Observation,
    Medication,
    Procedure,
    Allergy,
    Immunization,
    Careplan;

    public String topicName() {
        return "emr." + name().toLowerCase() + ".created";
    }

    /** True when this resource typically references a Patient (and maybe Encounter). */
    public boolean requiresPatientParent() {
        return this != Organization && this != Practitioner && this != Patient;
    }
}
