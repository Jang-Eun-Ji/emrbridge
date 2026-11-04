package com.emrbridge.backend.feature.kafka.config;

import com.emrbridge.backend.feature.kafka.event.EmrResourceCreatedEvent;
import com.emrbridge.backend.feature.kafka.event.EmrResourceType;
import com.emrbridge.backend.feature.kafka.event.FhirResourceConvertedEvent;
import com.emrbridge.backend.feature.kafka.event.FhirResourcePersistedEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

@EnableKafka
@Configuration
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);
        props.put(JacksonJsonSerializer.ADD_TYPE_INFO_HEADERS, false);
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    /** Creates emr.*.created topics for every {@link EmrResourceType}. */
    @Bean
    public KafkaAdmin.NewTopics emrResourceCreatedTopics() {
        NewTopic[] topics = Arrays.stream(EmrResourceType.values())
                .map(type -> TopicBuilder.name(type.topicName()).partitions(3).replicas(1).build())
                .toArray(NewTopic[]::new);
        return new KafkaAdmin.NewTopics(topics);
    }

    @Bean
    public NewTopic fhirResourceConvertedTopic(KafkaTopicNames topics) {
        return TopicBuilder.name(topics.getFhirResourceConverted()).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic fhirResourcePersistedTopic(KafkaTopicNames topics) {
        return TopicBuilder.name(topics.getFhirResourcePersisted()).partitions(3).replicas(1).build();
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, EmrResourceCreatedEvent> emrResourceCreatedKafkaListenerContainerFactory() {
        return typedFactory(EmrResourceCreatedEvent.class, "emrbridge-fhir-convert");
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, FhirResourceConvertedEvent> fhirResourceConvertedKafkaListenerContainerFactory() {
        return typedFactory(FhirResourceConvertedEvent.class, "emrbridge-fhir-persist");
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, FhirResourcePersistedEvent> fhirResourcePersistedKafkaListenerContainerFactory() {
        return typedFactory(FhirResourcePersistedEvent.class, "emrbridge-history");
    }

    private <T> ConcurrentKafkaListenerContainerFactory<String, T> typedFactory(Class<T> type, String groupId) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, JacksonJsonDeserializer.class);

        JacksonJsonDeserializer<T> deserializer = new JacksonJsonDeserializer<>(type, false);
        ConsumerFactory<String, T> consumerFactory = new DefaultKafkaConsumerFactory<>(
                props, new StringDeserializer(), deserializer);

        ConcurrentKafkaListenerContainerFactory<String, T> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        return factory;
    }
}
