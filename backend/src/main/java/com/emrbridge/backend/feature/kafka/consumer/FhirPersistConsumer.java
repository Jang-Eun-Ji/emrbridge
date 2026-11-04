package com.emrbridge.backend.feature.kafka.consumer;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.rest.api.MethodOutcome;
import ca.uhn.fhir.rest.client.api.IGenericClient;
import com.emrbridge.backend.feature.analytics.service.ConversionHistoryService;
import com.emrbridge.backend.feature.emr.domain.*;
import com.emrbridge.backend.feature.emr.repository.*;
import com.emrbridge.backend.feature.fhir.FhirIdentifierSystems;
import com.emrbridge.backend.feature.fhir.service.FhirDependencyEnsureService;
import com.emrbridge.backend.feature.kafka.config.KafkaTopicNames;
import com.emrbridge.backend.feature.kafka.event.EmrResourceType;
import com.emrbridge.backend.feature.kafka.event.FhirResourceConvertedEvent;
import com.emrbridge.backend.feature.kafka.event.FhirResourcePersistedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hl7.fhir.instance.model.api.IBaseResource;
import org.hl7.fhir.r4.model.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Consumes fhir.resource.converted → ensures parents on HAPI → conditional-create →
 * publishes fhir.resource.persisted.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FhirPersistConsumer {

    private final IGenericClient fhirClient;
    private final FhirContext fhirContext;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final KafkaTopicNames topics;
    private final ConversionHistoryService conversionHistoryService;
    private final FhirDependencyEnsureService dependencyEnsureService;

    private final EmrEncounterRepository encounterRepository;
    private final EmrConditionRepository conditionRepository;
    private final EmrObservationRepository observationRepository;
    private final EmrMedicationRepository medicationRepository;
    private final EmrProcedureRepository procedureRepository;
    private final EmrAllergyRepository allergyRepository;
    private final EmrImmunizationRepository immunizationRepository;
    private final EmrCareplanRepository careplanRepository;

    @KafkaListener(
            topics = "${kafka.topics.fhir-resource-converted}",
            containerFactory = "fhirResourceConvertedKafkaListenerContainerFactory"
    )
    public void onResourceConverted(FhirResourceConvertedEvent event) {
        log.info("Persisting FHIR {} emrResourceId={} correlationId={}",
                event.getResourceType(), event.getEmrResourceId(), event.getCorrelationId());
        try {
            ensureParentsIfNeeded(event);

            IBaseResource resource = fhirContext.newJsonParser().parseResource(event.getFhirJson());
            MethodOutcome outcome = persist(event.getResourceType(), resource);
            String fhirId = resolveFhirId(outcome, resource);

            FhirResourcePersistedEvent persisted = FhirResourcePersistedEvent.builder()
                    .correlationId(event.getCorrelationId())
                    .resourceType(event.getResourceType())
                    .emrResourceId(event.getEmrResourceId())
                    .emrPatientId(event.getEmrPatientId())
                    .syntheaPatientId(event.getSyntheaPatientId())
                    .fhirResourceId(fhirId)
                    .occurredAt(Instant.now())
                    .build();

            String key = event.getEmrPatientId() != null
                    ? String.valueOf(event.getEmrPatientId())
                    : String.valueOf(event.getEmrResourceId());
            kafkaTemplate.send(topics.getFhirResourcePersisted(), key, persisted);
            log.info("Published {} type={} correlationId={} fhirId={}",
                    topics.getFhirResourcePersisted(), event.getResourceType(),
                    event.getCorrelationId(), fhirId);
        } catch (Exception e) {
            log.error("HAPI persist failed type={} correlationId={}: {}",
                    event.getResourceType(), event.getCorrelationId(), e.getMessage(), e);
            conversionHistoryService.markFailed(event.getCorrelationId(), e.getMessage());
        }
    }

    private void ensureParentsIfNeeded(FhirResourceConvertedEvent event) {
        Long id = event.getEmrResourceId();
        switch (event.getResourceType()) {
            case Organization, Practitioner, Patient -> {
                // no parents
            }
            case Encounter -> {
                EmrEncounter encounter = encounterRepository.findByIdWithPatient(id)
                        .orElseThrow(() -> new IllegalStateException("EMR encounter missing: " + id));
                dependencyEnsureService.ensurePatient(encounter.getPatient());
                if (encounter.getOrganization() != null) {
                    dependencyEnsureService.ensureOrganization(encounter.getOrganization());
                }
            }
            case Condition -> ensureClinicalParents(conditionRepository.findByIdWithPatientAndEncounter(id)
                    .orElseThrow(() -> missing("Condition", id)));
            case Observation -> ensureClinicalParents(observationRepository.findByIdWithPatientAndEncounter(id)
                    .orElseThrow(() -> missing("Observation", id)));
            case Medication -> ensureClinicalParents(medicationRepository.findByIdWithPatientAndEncounter(id)
                    .orElseThrow(() -> missing("Medication", id)));
            case Procedure -> ensureClinicalParents(procedureRepository.findByIdWithPatientAndEncounter(id)
                    .orElseThrow(() -> missing("Procedure", id)));
            case Allergy -> ensureClinicalParents(allergyRepository.findByIdWithPatientAndEncounter(id)
                    .orElseThrow(() -> missing("Allergy", id)));
            case Immunization -> ensureClinicalParents(immunizationRepository.findByIdWithPatientAndEncounter(id)
                    .orElseThrow(() -> missing("Immunization", id)));
            case Careplan -> ensureClinicalParents(careplanRepository.findByIdWithPatientAndEncounter(id)
                    .orElseThrow(() -> missing("Careplan", id)));
        }
    }

    private void ensureClinicalParents(Object entity) {
        EmrPatient patient;
        EmrEncounter encounter;
        switch (entity) {
            case EmrCondition c -> {
                patient = c.getPatient();
                encounter = c.getEncounter();
            }
            case EmrObservation o -> {
                patient = o.getPatient();
                encounter = o.getEncounter();
            }
            case EmrMedication m -> {
                patient = m.getPatient();
                encounter = m.getEncounter();
            }
            case EmrProcedure p -> {
                patient = p.getPatient();
                encounter = p.getEncounter();
            }
            case EmrAllergy a -> {
                patient = a.getPatient();
                encounter = a.getEncounter();
            }
            case EmrImmunization i -> {
                patient = i.getPatient();
                encounter = i.getEncounter();
            }
            case EmrCareplan c -> {
                patient = c.getPatient();
                encounter = c.getEncounter();
            }
            default -> throw new IllegalArgumentException("Unsupported clinical entity: " + entity.getClass());
        }
        if (encounter != null && encounter.getId() != null) {
            encounter = encounterRepository.findByIdWithPatient(encounter.getId()).orElse(encounter);
        }
        dependencyEnsureService.ensurePatientAndOptionalEncounter(patient, encounter);
    }

    private MethodOutcome persist(EmrResourceType type, IBaseResource resource) {
        return switch (type) {
            case Organization -> conditional(
                    requireType(resource, Organization.class, type),
                    Organization.IDENTIFIER,
                    FhirIdentifierSystems.ORGANIZATION_ID);
            case Practitioner -> conditional(
                    requireType(resource, Practitioner.class, type),
                    Practitioner.IDENTIFIER,
                    FhirIdentifierSystems.PROVIDER_ID);
            case Patient -> {
                Patient patient = requireType(resource, Patient.class, type);
                String ssn = firstIdentifier(patient.getIdentifier(), FhirIdentifierSystems.US_SSN);
                yield fhirClient.create().resource(patient).conditional()
                        .where(Patient.IDENTIFIER.exactly()
                                .systemAndIdentifier(FhirIdentifierSystems.US_SSN, ssn))
                        .execute();
            }
            case Encounter -> conditional(
                    requireType(resource, Encounter.class, type),
                    Encounter.IDENTIFIER,
                    FhirIdentifierSystems.ENCOUNTER_ID);
            case Condition -> conditional(
                    requireType(resource, Condition.class, type),
                    Condition.IDENTIFIER,
                    FhirIdentifierSystems.CONDITION_ID);
            case Observation -> conditional(
                    requireType(resource, Observation.class, type),
                    Observation.IDENTIFIER,
                    FhirIdentifierSystems.OBSERVATION_ID);
            case Medication -> conditional(
                    requireType(resource, MedicationRequest.class, type),
                    MedicationRequest.IDENTIFIER,
                    FhirIdentifierSystems.MEDICATION_ID);
            case Procedure -> conditional(
                    requireType(resource, Procedure.class, type),
                    Procedure.IDENTIFIER,
                    FhirIdentifierSystems.PROCEDURE_ID);
            case Allergy -> conditional(
                    requireType(resource, AllergyIntolerance.class, type),
                    AllergyIntolerance.IDENTIFIER,
                    FhirIdentifierSystems.ALLERGY_ID);
            case Immunization -> conditional(
                    requireType(resource, Immunization.class, type),
                    Immunization.IDENTIFIER,
                    FhirIdentifierSystems.IMMUNIZATION_ID);
            case Careplan -> conditional(
                    requireType(resource, CarePlan.class, type),
                    CarePlan.IDENTIFIER,
                    FhirIdentifierSystems.CAREPLAN_ID);
        };
    }

    private <T extends IBaseResource> MethodOutcome conditional(
            T resource,
            ca.uhn.fhir.rest.gclient.TokenClientParam identifierParam,
            String system) {
        String value = firstIdentifier(identifiersOf(resource), system);
        return fhirClient.create()
                .resource(resource)
                .conditional()
                .where(identifierParam.exactly().systemAndIdentifier(system, value))
                .execute();
    }

    private static List<Identifier> identifiersOf(IBaseResource resource) {
        if (resource instanceof Organization o) {
            return o.getIdentifier();
        }
        if (resource instanceof Practitioner p) {
            return p.getIdentifier();
        }
        if (resource instanceof Encounter e) {
            return e.getIdentifier();
        }
        if (resource instanceof Condition c) {
            return c.getIdentifier();
        }
        if (resource instanceof Observation o) {
            return o.getIdentifier();
        }
        if (resource instanceof MedicationRequest m) {
            return m.getIdentifier();
        }
        if (resource instanceof Procedure p) {
            return p.getIdentifier();
        }
        if (resource instanceof AllergyIntolerance a) {
            return a.getIdentifier();
        }
        if (resource instanceof Immunization i) {
            return i.getIdentifier();
        }
        if (resource instanceof CarePlan c) {
            return c.getIdentifier();
        }
        throw new IllegalArgumentException("No identifier accessor for " + resource.getClass().getSimpleName());
    }

    private static String firstIdentifier(List<Identifier> identifiers, String system) {
        return identifiers.stream()
                .filter(id -> system.equals(id.getSystem()))
                .map(Identifier::getValue)
                .filter(v -> v != null && !v.isBlank())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "FHIR resource missing identifier system=" + system));
    }

    private static IllegalStateException missing(String label, Long id) {
        return new IllegalStateException("EMR " + label + " missing while ensuring deps: " + id);
    }

    private static <T extends IBaseResource> T requireType(
            IBaseResource resource, Class<T> type, EmrResourceType expected) {
        if (!type.isInstance(resource)) {
            throw new IllegalArgumentException(
                    "Expected FHIR " + expected + " but got " + resource.getClass().getSimpleName());
        }
        return type.cast(resource);
    }

    private static String resolveFhirId(MethodOutcome outcome, IBaseResource resource) {
        if (outcome.getId() != null) {
            return outcome.getId().getIdPart();
        }
        if (outcome.getResource() != null
                && outcome.getResource().getIdElement() != null
                && outcome.getResource().getIdElement().hasIdPart()) {
            return outcome.getResource().getIdElement().getIdPart();
        }
        if (resource.getIdElement() != null && resource.getIdElement().hasIdPart()) {
            return resource.getIdElement().getIdPart();
        }
        return "unknown";
    }
}
