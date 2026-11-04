package com.emrbridge.backend.feature.analytics.service;

import com.emrbridge.backend.feature.analytics.domain.ConversionHistory;
import com.emrbridge.backend.feature.analytics.domain.ConversionStatus;
import com.emrbridge.backend.feature.analytics.dto.ConversionHistoryDto;
import com.emrbridge.backend.feature.analytics.repository.ConversionHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConversionHistoryService {

    private final ConversionHistoryRepository conversionHistoryRepository;
    private final PipelineStageService pipelineStageService;

    @Transactional(transactionManager = "analyticsTransactionManager", propagation = Propagation.REQUIRES_NEW)
    public void markCreated(
            String correlationId,
            String resourceType,
            Long emrPatientId,
            Long emrResourceId,
            String syntheaPatientId) {
        ConversionHistory history = conversionHistoryRepository.findByCorrelationId(correlationId)
                .orElseGet(() -> ConversionHistory.builder()
                        .correlationId(correlationId)
                        .build());
        history.setResourceType(resourceType);
        history.setEmrPatientId(emrPatientId != null ? emrPatientId : -1L);
        history.setEmrResourceId(emrResourceId);
        history.setSyntheaPatientId(syntheaPatientId);
        history.setStatus(ConversionStatus.CREATED);
        history.setErrorMessage(null);
        conversionHistoryRepository.save(history);
        pipelineStageService.recordRunning(
                PipelineStageService.FHIR,
                "Kafka pipeline: " + resourceType + " created, awaiting FHIR conversion"
        );
        log.debug("Conversion history CREATED correlationId={} type={} emrResourceId={}",
                correlationId, resourceType, emrResourceId);
    }

    @Transactional(transactionManager = "analyticsTransactionManager", propagation = Propagation.REQUIRES_NEW)
    public void markConverted(String correlationId) {
        ConversionHistory history = require(correlationId);
        history.setStatus(ConversionStatus.CONVERTED);
        history.setConvertedAt(LocalDateTime.now());
        history.setErrorMessage(null);
        conversionHistoryRepository.save(history);
        pipelineStageService.recordRunning(
                PipelineStageService.FHIR,
                "Kafka pipeline: FHIR converted, awaiting HAPI persist"
        );
    }

    @Transactional(transactionManager = "analyticsTransactionManager", propagation = Propagation.REQUIRES_NEW)
    public void markPersisted(String correlationId, String fhirResourceId) {
        ConversionHistory history = require(correlationId);
        history.setStatus(ConversionStatus.PERSISTED);
        history.setFhirResourceId(fhirResourceId);
        history.setPersistedAt(LocalDateTime.now());
        history.setErrorMessage(null);
        conversionHistoryRepository.save(history);

        long persisted = conversionHistoryRepository.countByStatus(ConversionStatus.PERSISTED);
        pipelineStageService.recordSuccess(
                PipelineStageService.FHIR,
                persisted,
                "Kafka pipeline: FHIR resources persisted on HAPI (total persisted: " + persisted + ")"
        );
        log.info("Conversion history PERSISTED correlationId={} fhirId={}", correlationId, fhirResourceId);
    }

    @Transactional(transactionManager = "analyticsTransactionManager", propagation = Propagation.REQUIRES_NEW)
    public void markFailed(String correlationId, String errorMessage) {
        ConversionHistory history = conversionHistoryRepository.findByCorrelationId(correlationId)
                .orElseGet(() -> ConversionHistory.builder()
                        .correlationId(correlationId)
                        .emrPatientId(-1L)
                        .resourceType("Unknown")
                        .build());
        history.setStatus(ConversionStatus.FAILED);
        history.setErrorMessage(truncate(errorMessage));
        conversionHistoryRepository.save(history);
        pipelineStageService.recordFailure(PipelineStageService.FHIR, truncate(errorMessage));
    }

    @Transactional(transactionManager = "analyticsTransactionManager", readOnly = true)
    public List<ConversionHistoryDto> listRecent() {
        return conversionHistoryRepository.findTop50ByOrderByUpdatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    private ConversionHistory require(String correlationId) {
        return conversionHistoryRepository.findByCorrelationId(correlationId)
                .orElseThrow(() -> new IllegalStateException(
                        "No conversion_history row for correlationId=" + correlationId));
    }

    private ConversionHistoryDto toDto(ConversionHistory h) {
        return new ConversionHistoryDto(
                h.getId(),
                h.getCorrelationId(),
                h.getEmrPatientId(),
                h.getEmrResourceId(),
                h.getSyntheaPatientId(),
                h.getResourceType(),
                h.getStatus(),
                h.getFhirResourceId(),
                h.getErrorMessage(),
                h.getCreatedAt(),
                h.getUpdatedAt(),
                h.getConvertedAt(),
                h.getPersistedAt()
        );
    }

    private static String truncate(String message) {
        if (message == null) {
            return null;
        }
        return message.length() <= 1000 ? message : message.substring(0, 1000);
    }
}
