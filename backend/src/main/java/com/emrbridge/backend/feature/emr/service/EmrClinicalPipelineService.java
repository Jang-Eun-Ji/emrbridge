package com.emrbridge.backend.feature.emr.service;

import com.emrbridge.backend.feature.emr.domain.*;
import com.emrbridge.backend.feature.emr.repository.*;
import com.emrbridge.backend.feature.kafka.producer.EmrClinicalBatch;
import com.emrbridge.backend.feature.kafka.producer.EmrResourceEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * (Re)publishes EMR clinical rows onto the Kafka FHIR pipeline.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmrClinicalPipelineService {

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
    private final EmrResourceEventPublisher emrResourceEventPublisher;

    @Transactional
    public Map<String, Object> publishAllClinical() {
        EmrClinicalBatch batch = new EmrClinicalBatch(
                organizationRepository.findAll(),
                providerRepository.findAll(),
                patientRepository.findAll(),
                encounterRepository.findAllWithPatient(),
                conditionRepository.findAllWithPatientAndEncounter(),
                observationRepository.findAllWithPatientAndEncounter(),
                medicationRepository.findAllWithPatientAndEncounter(),
                procedureRepository.findAllWithPatientAndEncounter(),
                allergyRepository.findAllWithPatientAndEncounter(),
                immunizationRepository.findAllWithPatientAndEncounter(),
                careplanRepository.findAllWithPatientAndEncounter()
        );
        emrResourceEventPublisher.publishClinicalBatchAfterCommit(batch);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("organizations", size(batch.organizations()));
        result.put("providers", size(batch.providers()));
        result.put("patients", size(batch.patients()));
        result.put("encounters", size(batch.encounters()));
        result.put("conditions", size(batch.conditions()));
        result.put("observations", size(batch.observations()));
        result.put("medications", size(batch.medications()));
        result.put("procedures", size(batch.procedures()));
        result.put("allergies", size(batch.allergies()));
        result.put("immunizations", size(batch.immunizations()));
        result.put("careplans", size(batch.careplans()));
        result.put("message", "All EMR resource types queued for Kafka → FHIR → HAPI");
        log.info("Queued full clinical Kafka batch: {}", result);
        return result;
    }

    @Transactional
    public Map<String, Object> publishPatients() {
        List<EmrPatient> patients = patientRepository.findAll();
        emrResourceEventPublisher.publishPatientsCreatedAfterCommit(patients);
        return Map.of("queued", patients.size(), "topic", "emr.patient.created");
    }

    @Transactional
    public Map<String, Object> publishEncounters() {
        List<EmrEncounter> encounters = encounterRepository.findAllWithPatient();
        emrResourceEventPublisher.publishEncountersCreatedAfterCommit(encounters);
        return Map.of("queued", encounters.size(), "topic", "emr.encounter.created");
    }

    @Transactional
    public Map<String, Object> publishConditions() {
        List<EmrCondition> conditions = conditionRepository.findAllWithPatientAndEncounter();
        emrResourceEventPublisher.publishConditionsCreatedAfterCommit(conditions);
        return Map.of("queued", conditions.size(), "topic", "emr.condition.created");
    }

    @Transactional
    public Map<String, Object> publishPatient(Long emrPatientId) {
        EmrPatient patient = patientRepository.findById(emrPatientId)
                .orElseThrow(() -> new IllegalArgumentException("EMR patient not found: " + emrPatientId));
        emrResourceEventPublisher.publishPatientCreatedAfterCommit(patient);
        return Map.of("queued", 1, "emrPatientId", emrPatientId, "topic", "emr.patient.created");
    }

    @Transactional
    public Map<String, Object> publishEncounter(Long emrEncounterId) {
        EmrEncounter encounter = encounterRepository.findByIdWithPatient(emrEncounterId)
                .orElseThrow(() -> new IllegalArgumentException("EMR encounter not found: " + emrEncounterId));
        emrResourceEventPublisher.publishEncounterCreatedAfterCommit(encounter);
        return Map.of("queued", 1, "emrEncounterId", emrEncounterId, "topic", "emr.encounter.created");
    }

    @Transactional
    public Map<String, Object> publishCondition(Long emrConditionId) {
        EmrCondition condition = conditionRepository.findByIdWithPatientAndEncounter(emrConditionId)
                .orElseThrow(() -> new IllegalArgumentException("EMR condition not found: " + emrConditionId));
        emrResourceEventPublisher.publishConditionCreatedAfterCommit(condition);
        return Map.of("queued", 1, "emrConditionId", emrConditionId, "topic", "emr.condition.created");
    }

    private static int size(List<?> list) {
        return list == null ? 0 : list.size();
    }
}
