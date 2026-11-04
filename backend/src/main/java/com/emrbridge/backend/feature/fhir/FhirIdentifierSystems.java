package com.emrbridge.backend.feature.fhir;

/**
 * Identifier system URIs used for conditional create / reference resolution.
 */
public final class FhirIdentifierSystems {

    public static final String US_SSN = "http://hl7.org/fhir/sid/us-ssn";
    public static final String PATIENT_ID = "http://emrbridge.com/patient-id";
    public static final String ORGANIZATION_ID = "http://emrbridge.com/organization-id";
    public static final String PROVIDER_ID = "http://emrbridge.com/provider-id";
    public static final String ENCOUNTER_ID = "http://emrbridge.com/encounter-id";
    public static final String CONDITION_ID = "http://emrbridge.com/condition-id";
    public static final String OBSERVATION_ID = "http://emrbridge.com/observation-id";
    public static final String MEDICATION_ID = "http://emrbridge.com/medication-id";
    public static final String PROCEDURE_ID = "http://emrbridge.com/procedure-id";
    public static final String ALLERGY_ID = "http://emrbridge.com/allergy-id";
    public static final String IMMUNIZATION_ID = "http://emrbridge.com/immunization-id";
    public static final String CAREPLAN_ID = "http://emrbridge.com/careplan-id";

    private FhirIdentifierSystems() {
    }

    public static String patientRef(String syntheaPatientId) {
        return "Patient?identifier=" + PATIENT_ID + "|" + syntheaPatientId;
    }

    public static String encounterRef(String syntheaEncounterId) {
        return "Encounter?identifier=" + ENCOUNTER_ID + "|" + syntheaEncounterId;
    }
}
