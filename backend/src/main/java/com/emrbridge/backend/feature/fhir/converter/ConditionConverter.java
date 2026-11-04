package com.emrbridge.backend.feature.fhir.converter;

import com.emrbridge.backend.feature.emr.domain.EmrCondition;
import com.emrbridge.backend.feature.fhir.FhirIdentifierSystems;
import org.hl7.fhir.r4.model.*;
import org.springframework.stereotype.Component;

import static com.emrbridge.backend.feature.fhir.converter.FhirDateTimeUtil.toDateTimeTypeFromDate;

@Component
public class ConditionConverter {

    public Condition toFhir(EmrCondition emr) {
        Condition condition = new Condition();

        condition.addIdentifier()
                .setSystem(FhirIdentifierSystems.CONDITION_ID)
                .setValue(String.valueOf(emr.getId()));

        condition.setSubject(new Reference(
                FhirIdentifierSystems.patientRef(emr.getPatient().getSyntheaPatientId())));

        if (emr.getEncounter() != null && emr.getEncounter().getSyntheaId() != null) {
            condition.setEncounter(new Reference(
                    FhirIdentifierSystems.encounterRef(emr.getEncounter().getSyntheaId())));
        }

        if (emr.getCode() != null) {
            condition.setCode(new CodeableConcept().addCoding(
                    new Coding()
                            .setSystem("http://snomed.info/sct")
                            .setCode(emr.getCode())
                            .setDisplay(emr.getDescription())
            ));
        }

        if (emr.getStartDate() != null) {
            condition.setOnset(toDateTimeTypeFromDate(emr.getStartDate()));
        }

        if (emr.getStopDate() != null) {
            condition.setAbatement(toDateTimeTypeFromDate(emr.getStopDate()));
        }

        condition.setClinicalStatus(new CodeableConcept().addCoding(
                new Coding()
                        .setSystem("http://terminology.hl7.org/CodeSystem/condition-clinical")
                        .setCode(emr.getStopDate() != null ? "resolved" : "active")
        ));

        return condition;
    }
}