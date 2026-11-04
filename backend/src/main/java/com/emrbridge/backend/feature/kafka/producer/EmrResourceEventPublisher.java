package com.emrbridge.backend.feature.kafka.producer;

import com.emrbridge.backend.feature.analytics.service.ConversionHistoryService;
import com.emrbridge.backend.feature.emr.domain.*;
import com.emrbridge.backend.feature.kafka.config.KafkaTopicNames;
import com.emrbridge.backend.feature.kafka.event.EmrResourceCreatedEvent;
import com.emrbridge.backend.feature.kafka.event.EmrResourceType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Publishes EMR create events after DB commit. Topic = {@code emr.<type>.created}.
 * Persist-side dependency ensure covers cross-topic races.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmrResourceEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final KafkaTopicNames topics;
    private final ConversionHistoryService conversionHistoryService;

    public void publishClinicalBatchAfterCommit(EmrClinicalBatch batch) {
        List<EmrResourceCreatedEvent> events = new ArrayList<>();
        addAll(events, batch.organizations(), this::toOrganizationEvent);
        addAll(events, batch.providers(), this::toPractitionerEvent);
        addAll(events, batch.patients(), this::toPatientEvent);
        addAll(events, batch.encounters(), this::toEncounterEvent);
        addAll(events, batch.conditions(), this::toConditionEvent);
        addAll(events, batch.observations(), this::toObservationEvent);
        addAll(events, batch.medications(), this::toMedicationEvent);
        addAll(events, batch.procedures(), this::toProcedureEvent);
        addAll(events, batch.allergies(), this::toAllergyEvent);
        addAll(events, batch.immunizations(), this::toImmunizationEvent);
        addAll(events, batch.careplans(), this::toCareplanEvent);
        publishAfterCommit(events);
    }

    public void publishAfterCommit(Collection<EmrResourceCreatedEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        List<EmrResourceCreatedEvent> copy = List.copyOf(events);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    copy.forEach(EmrResourceEventPublisher.this::send);
                }
            });
        } else {
            copy.forEach(this::send);
        }
    }

    public void publishPatientsCreatedAfterCommit(Collection<EmrPatient> patients) {
        publishMapped(patients, this::toPatientEvent);
    }

    public void publishPatientCreatedAfterCommit(EmrPatient patient) {
        publishAfterCommit(List.of(toPatientEvent(patient)));
    }

    public void publishEncountersCreatedAfterCommit(Collection<EmrEncounter> encounters) {
        publishMapped(encounters, this::toEncounterEvent);
    }

    public void publishEncounterCreatedAfterCommit(EmrEncounter encounter) {
        publishAfterCommit(List.of(toEncounterEvent(encounter)));
    }

    public void publishConditionsCreatedAfterCommit(Collection<EmrCondition> conditions) {
        publishMapped(conditions, this::toConditionEvent);
    }

    public void publishConditionCreatedAfterCommit(EmrCondition condition) {
        publishAfterCommit(List.of(toConditionEvent(condition)));
    }

    private <T> void publishMapped(Collection<T> items, Function<T, EmrResourceCreatedEvent> mapper) {
        if (items == null || items.isEmpty()) {
            return;
        }
        publishAfterCommit(items.stream().map(mapper).toList());
    }

    private <T> void addAll(
            List<EmrResourceCreatedEvent> events,
            Collection<T> items,
            Function<T, EmrResourceCreatedEvent> mapper) {
        if (items != null) {
            items.forEach(item -> events.add(mapper.apply(item)));
        }
    }

    private EmrResourceCreatedEvent toOrganizationEvent(EmrOrganization org) {
        return base(EmrResourceType.Organization, org.getId(), null, null, org.getSyntheaId());
    }

    private EmrResourceCreatedEvent toPractitionerEvent(EmrProvider provider) {
        return base(EmrResourceType.Practitioner, provider.getId(), null, null, provider.getSyntheaId());
    }

    private EmrResourceCreatedEvent toPatientEvent(EmrPatient patient) {
        return base(EmrResourceType.Patient, patient.getId(), patient.getId(),
                patient.getSyntheaPatientId(), patient.getSyntheaPatientId());
    }

    private EmrResourceCreatedEvent toEncounterEvent(EmrEncounter encounter) {
        EmrPatient patient = encounter.getPatient();
        return base(EmrResourceType.Encounter, encounter.getId(),
                patient != null ? patient.getId() : null,
                patient != null ? patient.getSyntheaPatientId() : null,
                encounter.getSyntheaId());
    }

    private EmrResourceCreatedEvent toConditionEvent(EmrCondition condition) {
        return clinical(EmrResourceType.Condition, condition.getId(), condition.getPatient(),
                String.valueOf(condition.getId()));
    }

    private EmrResourceCreatedEvent toObservationEvent(EmrObservation observation) {
        return clinical(EmrResourceType.Observation, observation.getId(), observation.getPatient(),
                String.valueOf(observation.getId()));
    }

    private EmrResourceCreatedEvent toMedicationEvent(EmrMedication medication) {
        return clinical(EmrResourceType.Medication, medication.getId(), medication.getPatient(),
                String.valueOf(medication.getId()));
    }

    private EmrResourceCreatedEvent toProcedureEvent(EmrProcedure procedure) {
        return clinical(EmrResourceType.Procedure, procedure.getId(), procedure.getPatient(),
                String.valueOf(procedure.getId()));
    }

    private EmrResourceCreatedEvent toAllergyEvent(EmrAllergy allergy) {
        return clinical(EmrResourceType.Allergy, allergy.getId(), allergy.getPatient(),
                String.valueOf(allergy.getId()));
    }

    private EmrResourceCreatedEvent toImmunizationEvent(EmrImmunization immunization) {
        return clinical(EmrResourceType.Immunization, immunization.getId(), immunization.getPatient(),
                String.valueOf(immunization.getId()));
    }

    private EmrResourceCreatedEvent toCareplanEvent(EmrCareplan careplan) {
        return clinical(EmrResourceType.Careplan, careplan.getId(), careplan.getPatient(),
                careplan.getSyntheaId());
    }

    private EmrResourceCreatedEvent clinical(
            EmrResourceType type, Long emrResourceId, EmrPatient patient, String syntheaResourceId) {
        return base(type, emrResourceId,
                patient != null ? patient.getId() : null,
                patient != null ? patient.getSyntheaPatientId() : null,
                syntheaResourceId);
    }

    private EmrResourceCreatedEvent base(
            EmrResourceType type,
            Long emrResourceId,
            Long emrPatientId,
            String syntheaPatientId,
            String syntheaResourceId) {
        return EmrResourceCreatedEvent.builder()
                .correlationId(UUID.randomUUID().toString())
                .resourceType(type)
                .emrResourceId(emrResourceId)
                .emrPatientId(emrPatientId)
                .syntheaPatientId(syntheaPatientId)
                .syntheaResourceId(syntheaResourceId)
                .occurredAt(Instant.now())
                .build();
    }

    private void send(EmrResourceCreatedEvent event) {
        String topic = topics.topicFor(event.getResourceType());
        try {
            conversionHistoryService.markCreated(
                    event.getCorrelationId(),
                    event.getResourceType().name(),
                    event.getEmrPatientId(),
                    event.getEmrResourceId(),
                    event.getSyntheaPatientId()
            );
            String key = event.getEmrPatientId() != null
                    ? String.valueOf(event.getEmrPatientId())
                    : String.valueOf(event.getEmrResourceId());
            kafkaTemplate.send(topic, key, event);
            log.info("Published {} type={} emrResourceId={} correlationId={}",
                    topic, event.getResourceType(), event.getEmrResourceId(), event.getCorrelationId());
        } catch (Exception e) {
            log.error("Failed to publish {} for emrResourceId={}: {}",
                    topic, event.getEmrResourceId(), e.getMessage(), e);
            conversionHistoryService.markFailed(event.getCorrelationId(), e.getMessage());
        }
    }
}
