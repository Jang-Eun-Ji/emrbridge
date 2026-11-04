package com.emrbridge.backend.feature.emr.controller;

import com.emrbridge.backend.feature.emr.service.EmrClinicalPipelineService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Endpoints to (re)publish EMR clinical rows onto the Kafka FHIR pipeline.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/emr/pipeline")
public class EmrPatientPipelineController {

    private final EmrClinicalPipelineService emrClinicalPipelineService;

    /** Patient → Encounter → Condition in one shot. */
    @PostMapping("/publish-clinical")
    public ResponseEntity<Map<String, Object>> publishAllClinical() {
        return ResponseEntity.ok(emrClinicalPipelineService.publishAllClinical());
    }

    @PostMapping("/publish-patients")
    public ResponseEntity<Map<String, Object>> publishAllPatients() {
        return ResponseEntity.ok(emrClinicalPipelineService.publishPatients());
    }

    @PostMapping("/publish-patients/{id}")
    public ResponseEntity<Map<String, Object>> publishPatient(@PathVariable("id") Long id) {
        return ResponseEntity.ok(emrClinicalPipelineService.publishPatient(id));
    }

    @PostMapping("/publish-encounters")
    public ResponseEntity<Map<String, Object>> publishAllEncounters() {
        return ResponseEntity.ok(emrClinicalPipelineService.publishEncounters());
    }

    @PostMapping("/publish-encounters/{id}")
    public ResponseEntity<Map<String, Object>> publishEncounter(@PathVariable("id") Long id) {
        return ResponseEntity.ok(emrClinicalPipelineService.publishEncounter(id));
    }

    @PostMapping("/publish-conditions")
    public ResponseEntity<Map<String, Object>> publishAllConditions() {
        return ResponseEntity.ok(emrClinicalPipelineService.publishConditions());
    }

    @PostMapping("/publish-conditions/{id}")
    public ResponseEntity<Map<String, Object>> publishCondition(@PathVariable("id") Long id) {
        return ResponseEntity.ok(emrClinicalPipelineService.publishCondition(id));
    }
}
