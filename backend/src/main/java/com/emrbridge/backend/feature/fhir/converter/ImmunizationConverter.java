package com.emrbridge.backend.feature.fhir.converter;

import com.emrbridge.backend.feature.emr.domain.EmrImmunization;
import com.emrbridge.backend.feature.fhir.FhirIdentifierSystems;
import org.hl7.fhir.r4.model.*;
import org.springframework.stereotype.Component;

import static com.emrbridge.backend.feature.fhir.converter.FhirDateTimeUtil.toDateTimeType;

@Component
public class ImmunizationConverter {

    public Immunization toFhir(EmrImmunization emr) {
        Immunization immunization = new Immunization();

        immunization.addIdentifier()
                .setSystem(FhirIdentifierSystems.IMMUNIZATION_ID)
                .setValue(String.valueOf(emr.getId()));

        immunization.setStatus(Immunization.ImmunizationStatus.COMPLETED);
        immunization.setPatient(new Reference(FhirIdentifierSystems.patientRef(emr.getPatient().getSyntheaPatientId())));

        if (emr.getEncounter() != null && emr.getEncounter().getSyntheaId() != null) {
            immunization.setEncounter(new Reference(
                    FhirIdentifierSystems.encounterRef(emr.getEncounter().getSyntheaId())));
        }

        if (emr.getCode() != null) {
            immunization.setVaccineCode(new CodeableConcept().addCoding(
                    new Coding()
                            .setSystem("http://hl7.org/fhir/sid/cvx")
                            .setCode(emr.getCode())
                            .setDisplay(emr.getDescription())
            ));
        }

        if (emr.getImmDate() != null) {
            immunization.setOccurrence(toDateTimeType(emr.getImmDate()));
        }

        immunization.setPrimarySource(true);
        return immunization;
    }
}
