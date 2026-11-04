package com.emrbridge.backend.feature.analytics.dto;

import com.emrbridge.backend.feature.analytics.domain.ConversionStatus;

import java.time.LocalDateTime;

public record ConversionHistoryDto(
        Long id,
        String correlationId,
        Long emrPatientId,
        Long emrResourceId,
        String syntheaPatientId,
        String resourceType,
        ConversionStatus status,
        String fhirResourceId,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime convertedAt,
        LocalDateTime persistedAt
) {
}
