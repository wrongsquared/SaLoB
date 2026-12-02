package com.salob.user_service.config;

import com.salob.proto.common.KafkaTopics;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.MicrometerConsumerListener;
import org.springframework.kafka.core.MicrometerProducerListener;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

	private static final String TRUSTED_PACKAGES = "com.salob.proto.events";
	private static final long RETRY_INTERVAL_MS = 1000L;
	private static final long MAX_RETRIES = 2L;

	@Value("${spring.kafka.bootstrap-servers}")
	private String bootstrapServers;

	@Bean
	public ProducerFactory<String, Object> producerFactory(MeterRegistry meterRegistry) {
		Map<String, Object> props = new HashMap<>();
		props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
		props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
		props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
		props.put(ProducerConfig.ACKS_CONFIG, "all");
		props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
		DefaultKafkaProducerFactory<String, Object> factory = new DefaultKafkaProducerFactory<>(props);
		factory.addListener(new MicrometerProducerListener<>(meterRegistry));
		return factory;
	}

	@Bean
	public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory,
			ObservationRegistry observationRegistry) {
		KafkaTemplate<String, Object> template = new KafkaTemplate<>(producerFactory);
		template.setObservationRegistry(observationRegistry);
		template.setObservationEnabled(true);
		return template;
	}

	@Bean
	public ConsumerFactory<String, Object> consumerFactory(MeterRegistry meterRegistry) {
		Map<String, Object> props = new HashMap<>();
		props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
		props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, JsonDeserializer.class);
		props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
		props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
		props.put(JsonDeserializer.TRUSTED_PACKAGES, TRUSTED_PACKAGES);
		DefaultKafkaConsumerFactory<String, Object> factory = new DefaultKafkaConsumerFactory<>(props);
		factory.addListener(new MicrometerConsumerListener<>(meterRegistry));
		return factory;
	}

	@Bean
	public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, Object> kafkaTemplate) {
		DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
				(record, ex) -> new TopicPartition(record.topic() + KafkaTopics.DLQ_SUFFIX, -1));
		return new DefaultErrorHandler(recoverer, new FixedBackOff(RETRY_INTERVAL_MS, MAX_RETRIES));
	}

	@Bean
	public ConcurrentKafkaListenerContainerFactory<String, Object> kafkaListenerContainerFactory(
			ConsumerFactory<String, Object> consumerFactory, DefaultErrorHandler kafkaErrorHandler,
			ObservationRegistry observationRegistry) {
		var factory = new ConcurrentKafkaListenerContainerFactory<String, Object>();
		factory.setConsumerFactory(consumerFactory);
		factory.setCommonErrorHandler(kafkaErrorHandler);
		factory.getContainerProperties().setObservationEnabled(true);
		factory.getContainerProperties().setObservationRegistry(observationRegistry);
		return factory;
	}

	@Bean
	public KafkaAdmin.NewTopics wtfTopics() {
		return new KafkaAdmin.NewTopics(wtfTopicDefinitions());
	}

	static NewTopic[] wtfTopicDefinitions() {
		return new NewTopic[]{TopicBuilder.name(KafkaTopics.WTF_ENTRY_CREATED).partitions(1).replicas(1).build(),
				TopicBuilder.name(KafkaTopics.WTF_VOTE_CAST).partitions(1).replicas(1).build(),
				TopicBuilder.name(KafkaTopics.WTF_FLAG_RAISED).partitions(1).replicas(1).build(),
				deadLetter(KafkaTopics.WTF_ENTRY_CREATED), deadLetter(KafkaTopics.WTF_VOTE_CAST),
				deadLetter(KafkaTopics.WTF_FLAG_RAISED)};
	}

	private static NewTopic deadLetter(String topic) {
		return TopicBuilder.name(topic + KafkaTopics.DLQ_SUFFIX).partitions(1).replicas(1).build();
	}
}
