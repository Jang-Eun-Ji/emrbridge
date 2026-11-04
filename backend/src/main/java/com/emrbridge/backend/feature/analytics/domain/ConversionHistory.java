package com.emrbridge.backend.feature.analytics.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "conversion_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "correlation_id", nullable = false, unique = true, length = 64)
    private String correlationId;

    @Column(name = "emr_patient_id", nullable = false)
    private Long emrPatientId;

    /** PK of the EMR entity for this run (patient / encounter / condition id). */
    @Column(name = "emr_resource_id")
    private Long emrResourceId;

    @Column(name = "synthea_patient_id", length = 100)
    private String syntheaPatientId;

    @Column(name = "resource_type", nullable = false, length = 50)
    @Builder.Default
    private String resourceType = "Patient";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ConversionStatus status;

    @Column(name = "fhir_resource_id", length = 100)
    private String fhirResourceId;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "converted_at")
    private LocalDateTime convertedAt;

    @Column(name = "persisted_at")
    private LocalDateTime persistedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
