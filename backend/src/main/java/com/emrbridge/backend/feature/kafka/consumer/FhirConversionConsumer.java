package com.emrbridge.backend.feature.kafka.consumer;

import ca.uhn.fhir.context.FhirContext;
import com.emrbridge.backend.feature.analytics.service.ConversionHistoryService;
import com.emrbridge.backend.feature.emr.domain.*;
import com.emrbridge.backend.feature.emr.repository.*;
import com.emrbridge.backend.feature.fhir.converter.*;
import com.emrbridge.backend.feature.kafka.config.KafkaTopicNames;
import com.emrbridge.backend.feature.kafka.event.EmrResourceCreatedEvent;
import com.emrbridge.backend.feature.kafka.event.FhirResourceConvertedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hl7.fhir.instance.model.api.IBaseResource;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Consumes {@code emr.*.created} → converts EMR row to FHIR R4 JSON →
 * publishes fhir.resource.converted.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FhirConversionConsumer {

    private final EmrOrganizationRepository organizationRepository;
    private final EmrProviderRepository providerRepository;
    private final EmrPatientRepository patientRepository;
    private final EmrEncounterRepository encounterRepository;
    private final EmrConditionRepository conditionRepository;
    private final EmrObservationRepository observationRepository;
    private final EmrMedicationRepository medicationRepository;
    private final EmrProcedureRepository procedureRepository;
    private final EmrAllergyRepository allergyRepository;
    private final EmrImmunizationRepository immunizationRepository;
    private final EmrCareplanRepository careplanRepository;

    private final OrganizationConverter organizationConverter;
    private final ProviderConverter providerConverter;
    private final PatientConverter patientConverter;
    private final EncounterConverter encounterConverter;
    private final ConditionConverter conditionConverter;
    private final ObservationConverter observationConverter;
    private final MedicationConverter medicationConverter;
    private final ProcedureConverter procedureConverter;
    private final AllergyConverter allergyConverter;
    private final ImmunizationConverter immunizationConverter;
    private final CareplanConverter careplanConverter;

    private final FhirContext fhirContext;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final KafkaTopicNames topics;
    private final ConversionHistoryService conversionHistoryService;

    @KafkaListener(
            topicPattern = "emr\\..+\\.created",
            containerFactory = "emrResourceCreatedKafkaListenerContainerFactory"
    )
    public void onResourceCreated(EmrResourceCreatedEvent event) {
        log.info("Converting EMR {} id={} correlationId={}",
                event.getResourceType(), event.getEmrResourceId(), event.getCorrelationId());
        try {
            IBaseResource fhirResource = convert(event);
            String fhirJson = fhirContext.newJsonParser().encodeResourceToString(fhirResource);

            FhirResourceConvertedEvent converted = FhirResourceConvertedEvent.builder()
                    .correlationId(event.getCorrelationId())
                    .resourceType(event.getResourceType())
                    .emrResourceId(event.getEmrResourceId())
                    .emrPatientId(event.getEmrPatientId())
                    .syntheaPatientId(event.getSyntheaPatientId())
                    .syntheaResourceId(event.getSyntheaResourceId())
                    .fhirJson(fhirJson)
                    .occurredAt(Instant.now())
                    .build();

            conversionHistoryService.markConverted(event.getCorrelationId());
            String key = event.getEmrPatientId() != null
                    ? String.valueOf(event.getEmrPatientId())
                    : String.valueOf(event.getEmrResourceId());
            kafkaTemplate.send(topics.getFhirResourceConverted(), key, converted);
            log.info("Published {} type={} correlationId={}",
                    topics.getFhirResourceConverted(), event.getResourceType(), event.getCorrelationId());
        } catch (Exception e) {
            log.error("FHIR conversion failed type={} correlationId={}: {}",
                    event.getResourceType(), event.getCorrelationId(), e.getMessage(), e);
            conversionHistoryService.markFailed(event.getCorrelationId(), e.getMessage());
        }
    }

    private IBaseResource convert(EmrResourceCreatedEvent event) {
        Long id = event.getEmrResourceId();
        return switch (event.getResourceType()) {
            case Organization -> organizationConverter.toFhir(require(
                    organizationRepository.findById(id), "Organization", id));
            case Practitioner -> providerConverter.toFhir(require(
                    providerRepository.findById(id), "Practitioner", id));
            case Patient -> {
                EmrPatient emr = require(patientRepository.findById(id), "Patient", id);
                if (emr.getSsn() == null || emr.getSsn().isBlank()) {
                    throw new IllegalStateException(
                            "Patient has no SSN; cannot produce idempotent FHIR Patient: "
                                    + emr.getSyntheaPatientId());
                }
                yield patientConverter.toFhir(emr);
            }
            case Encounter -> {
                EmrEncounter emr = require(encounterRepository.findByIdWithPatient(id), "Encounter", id);
                if (emr.getPatient() == null) {
                    throw new IllegalStateException("Encounter has no patient, syntheaId=" + emr.getSyntheaId());
                }
                yield encounterConverter.toFhir(emr);
            }
            case Condition -> conditionConverter.toFhir(requirePatient(
                    conditionRepository.findByIdWithPatientAndEncounter(id), "Condition", id));
            case Observation -> observationConverter.toFhir(requirePatient(
                    observationRepository.findByIdWithPatientAndEncounter(id), "Observation", id));
            case Medication -> medicationConverter.toFhir(requirePatient(
                    medicationRepository.findByIdWithPatientAndEncounter(id), "Medication", id));
            case Procedure -> procedureConverter.toFhir(requirePatient(
                    procedureRepository.findByIdWithPatientAndEncounter(id), "Procedure", id));
            case Allergy -> allergyConverter.toFhir(requirePatient(
                    allergyRepository.findByIdWithPatientAndEncounter(id), "Allergy", id));
            case Immunization -> immunizationConverter.toFhir(requirePatient(
                    immunizationRepository.findByIdWithPatientAndEncounter(id), "Immunization", id));
            case Careplan -> careplanConverter.toFhir(requirePatient(
                    careplanRepository.findByIdWithPatientAndEncounter(id), "Careplan", id));
        };
    }

    private <T> T require(java.util.Optional<T> optional, String label, Long id) {
        return optional.orElseThrow(() -> new IllegalStateException("EMR " + label + " not found: " + id));
    }

    private <T> T requirePatient(java.util.Optional<T> optional, String label, Long id) {
        T entity = require(optional, label, id);
        EmrPatient patient = switch (entity) {
            case EmrCondition c -> c.getPatient();
            case EmrObservation o -> o.getPatient();
            case EmrMedication m -> m.getPatient();
            case EmrProcedure p -> p.getPatient();
            case EmrAllergy a -> a.getPatient();
            case EmrImmunization i -> i.getPatient();
            case EmrCareplan c -> c.getPatient();
            default -> null;
        };
        if (patient == null) {
            throw new IllegalStateException(label + " has no patient reference, id=" + id);
        }
        return entity;
    }
}
