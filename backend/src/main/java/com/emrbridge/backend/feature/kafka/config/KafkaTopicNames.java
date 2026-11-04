package com.emrbridge.backend.feature.kafka.config;

import com.emrbridge.backend.feature.kafka.event.EmrResourceType;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Getter
@Component
public class KafkaTopicNames {

    @Value("${kafka.topics.fhir-resource-converted}")
    private String fhirResourceConverted;

    @Value("${kafka.topics.fhir-resource-persisted}")
    private String fhirResourcePersisted;

    public String topicFor(EmrResourceType type) {
        return type.topicName();
    }
}
