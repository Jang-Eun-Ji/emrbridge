package com.emrbridge.backend.feature.kafka.producer;

import com.emrbridge.backend.feature.emr.domain.*;

import java.util.List;

/**
 * Snapshot of EMR rows to publish after an import transaction commits.
 */
public record EmrClinicalBatch(
        List<EmrOrganization> organizations,
        List<EmrProvider> providers,
        List<EmrPatient> patients,
        List<EmrEncounter> encounters,
        List<EmrCondition> conditions,
        List<EmrObservation> observations,
        List<EmrMedication> medications,
        List<EmrProcedure> procedures,
        List<EmrAllergy> allergies,
        List<EmrImmunization> immunizations,
        List<EmrCareplan> careplans
) {
}
