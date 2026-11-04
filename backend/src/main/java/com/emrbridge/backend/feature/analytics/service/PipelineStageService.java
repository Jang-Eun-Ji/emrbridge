package com.emrbridge.backend.feature.analytics.service;

import com.emrbridge.backend.feature.analytics.domain.PipelineStage;
import com.emrbridge.backend.feature.analytics.dto.PipelineStageStatusDto;
import com.emrbridge.backend.feature.analytics.repository.PipelineStageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Persists EMR / FHIR / Analytics pipeline run metadata in Analytics DB
 * so the frontend only reads from Analytics.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PipelineStageService {

    public static final String EMR = "emr";
    public static final String FHIR = "fhir";
    public static final String ANALYTICS = "analytics";

    private static final List<String> ORDERED_KEYS = List.of(EMR, FHIR, ANALYTICS);

    private final PipelineStageRepository pipelineStageRepository;

    @Transactional(transactionManager = "analyticsTransactionManager", propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(String stageKey, long recordCount, String message) {
        PipelineStage stage = getOrCreate(stageKey);
        stage.setStatus("succeeded");
        stage.setRecordCount(recordCount);
        stage.setLastRunAt(LocalDateTime.now());
        stage.setMessage(message);
        pipelineStageRepository.save(stage);
        log.info("Pipeline stage '{}' recorded success count={} at {}", stageKey, recordCount, stage.getLastRunAt());
    }

    @Transactional(transactionManager = "analyticsTransactionManager", propagation = Propagation.REQUIRES_NEW)
    public void recordRunning(String stageKey, String message) {
        PipelineStage stage = getOrCreate(stageKey);
        stage.setStatus("running");
        stage.setLastRunAt(LocalDateTime.now());
        stage.setMessage(truncate(message));
        pipelineStageRepository.save(stage);
        log.info("Pipeline stage '{}' recorded running: {}", stageKey, message);
    }

    @Transactional(transactionManager = "analyticsTransactionManager", propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String stageKey, String message) {
        PipelineStage stage = getOrCreate(stageKey);
        stage.setStatus("failed");
        stage.setLastRunAt(LocalDateTime.now());
        stage.setMessage(truncate(message));
        pipelineStageRepository.save(stage);
        log.warn("Pipeline stage '{}' recorded failure: {}", stageKey, message);
    }

    @Transactional(transactionManager = "analyticsTransactionManager", readOnly = true)
    public List<PipelineStageStatusDto> listStages() {
        return ORDERED_KEYS.stream()
                .map(key -> pipelineStageRepository.findById(key)
                        .map(this::toDto)
                        .orElseGet(() -> new PipelineStageStatusDto(key, "idle", null, null, "Not run yet")))
                .toList();
    }

    private PipelineStage getOrCreate(String stageKey) {
        return pipelineStageRepository.findById(stageKey)
                .orElseGet(() -> PipelineStage.builder()
                        .stageKey(stageKey)
                        .status("idle")
                        .message("Not run yet")
                        .build());
    }

    private PipelineStageStatusDto toDto(PipelineStage stage) {
        return new PipelineStageStatusDto(
                stage.getStageKey(),
                stage.getStatus(),
                stage.getRecordCount(),
                stage.getLastRunAt(),
                stage.getMessage()
        );
    }

    private static String truncate(String message) {
        if (message == null) {
            return null;
        }
        return message.length() <= 500 ? message : message.substring(0, 500);
    }
}
