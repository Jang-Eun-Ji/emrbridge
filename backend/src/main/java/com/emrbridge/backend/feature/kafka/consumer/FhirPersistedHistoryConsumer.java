package com.emrbridge.backend.feature.kafka.consumer;

import com.emrbridge.backend.feature.analytics.service.ConversionHistoryService;
import com.emrbridge.backend.feature.kafka.event.FhirResourcePersistedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes fhir.resource.persisted → writes conversion/load history and
 * updates pipeline_stage status in Analytics DB.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FhirPersistedHistoryConsumer {

    private final ConversionHistoryService conversionHistoryService;

    @KafkaListener(
            topics = "${kafka.topics.fhir-resource-persisted}",
            containerFactory = "fhirResourcePersistedKafkaListenerContainerFactory"
    )
    public void onResourcePersisted(FhirResourcePersistedEvent event) {
        log.info("Recording persist history correlationId={} fhirId={}",
                event.getCorrelationId(), event.getFhirResourceId());
        try {
            conversionHistoryService.markPersisted(
                    event.getCorrelationId(),
                    event.getFhirResourceId()
            );
        } catch (Exception e) {
            log.error("Failed to record persist history correlationId={}: {}",
                    event.getCorrelationId(), e.getMessage(), e);
            conversionHistoryService.markFailed(event.getCorrelationId(), e.getMessage());
        }
    }
}
