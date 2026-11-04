package com.emrbridge.backend.feature.fhir.service;

import ca.uhn.fhir.rest.api.MethodOutcome;
import ca.uhn.fhir.rest.client.api.IGenericClient;
import com.emrbridge.backend.feature.emr.domain.EmrEncounter;
import com.emrbridge.backend.feature.emr.domain.EmrOrganization;
import com.emrbridge.backend.feature.emr.domain.EmrPatient;
import com.emrbridge.backend.feature.fhir.FhirIdentifierSystems;
import com.emrbridge.backend.feature.fhir.converter.EncounterConverter;
import com.emrbridge.backend.feature.fhir.converter.OrganizationConverter;
import com.emrbridge.backend.feature.fhir.converter.PatientConverter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hl7.fhir.instance.model.api.IBaseResource;
import org.hl7.fhir.r4.model.Encounter;
import org.hl7.fhir.r4.model.Organization;
import org.hl7.fhir.r4.model.Patient;
import org.springframework.stereotype.Service;

/**
 * Upserts missing parent FHIR resources on HAPI before a dependent resource is stored.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FhirDependencyEnsureService {

    private final IGenericClient fhirClient;
    private final PatientConverter patientConverter;
    private final EncounterConverter encounterConverter;
    private final OrganizationConverter organizationConverter;

    public String ensureOrganization(EmrOrganization emr) {
        if (emr == null) {
            throw new IllegalStateException("Cannot ensure FHIR Organization: EMR organization is null");
        }
        MethodOutcome outcome = fhirClient.create()
                .resource(organizationConverter.toFhir(emr))
                .conditional()
                .where(Organization.IDENTIFIER.exactly()
                        .systemAndIdentifier(FhirIdentifierSystems.ORGANIZATION_ID, emr.getSyntheaId()))
                .execute();
        return resolveFhirId(outcome);
    }

    public String ensurePatient(EmrPatient emr) {
        if (emr == null) {
            throw new IllegalStateException("Cannot ensure FHIR Patient: EMR patient is null");
        }
        if (emr.getSsn() == null || emr.getSsn().isBlank()) {
            throw new IllegalStateException(
                    "Cannot ensure FHIR Patient without SSN, syntheaId=" + emr.getSyntheaPatientId());
        }
        MethodOutcome outcome = fhirClient.create()
                .resource(patientConverter.toFhir(emr))
                .conditional()
                .where(Patient.IDENTIFIER.exactly()
                        .systemAndIdentifier(FhirIdentifierSystems.US_SSN, emr.getSsn()))
                .execute();
        return resolveFhirId(outcome);
    }

    public String ensureEncounter(EmrEncounter emr) {
        if (emr == null) {
            throw new IllegalStateException("Cannot ensure FHIR Encounter: EMR encounter is null");
        }
        if (emr.getPatient() == null) {
            throw new IllegalStateException(
                    "Cannot ensure FHIR Encounter without patient, syntheaId=" + emr.getSyntheaId());
        }
        ensurePatient(emr.getPatient());
        if (emr.getOrganization() != null) {
            ensureOrganization(emr.getOrganization());
        }
        MethodOutcome outcome = fhirClient.create()
                .resource(encounterConverter.toFhir(emr))
                .conditional()
                .where(Encounter.IDENTIFIER.exactly()
                        .systemAndIdentifier(FhirIdentifierSystems.ENCOUNTER_ID, emr.getSyntheaId()))
                .execute();
        return resolveFhirId(outcome);
    }

    public void ensurePatientAndOptionalEncounter(EmrPatient patient, EmrEncounter encounter) {
        ensurePatient(patient);
        if (encounter != null) {
            ensureEncounter(encounter);
        }
    }

    private static String resolveFhirId(MethodOutcome outcome) {
        if (outcome.getId() != null) {
            return outcome.getId().getIdPart();
        }
        IBaseResource resource = outcome.getResource();
        if (resource != null && resource.getIdElement() != null && resource.getIdElement().hasIdPart()) {
            return resource.getIdElement().getIdPart();
        }
        return "unknown";
    }
}
