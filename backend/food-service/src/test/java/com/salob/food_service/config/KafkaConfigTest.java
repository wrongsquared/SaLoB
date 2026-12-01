package com.salob.food_service.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.salob.food_service.common.kafka.WtfEventConsumer;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.annotation.KafkaListener;

class KafkaConfigTest {

	@Test
	void declaresEveryWtfTopicAndItsDeadLetter() {
		Set<String> names = Arrays.stream(KafkaConfig.wtfTopicDefinitions()).map(NewTopic::name)
				.collect(Collectors.toSet());

		assertEquals(Set.of("wtf.entry.created", "wtf.vote.cast", "wtf.flag.raised", "wtf.entry.created.dlq",
				"wtf.vote.cast.dlq", "wtf.flag.raised.dlq"), names);
	}

	@Test
	void springBootKafkaAutoConfigurationIsOnTheClasspath() throws ClassNotFoundException {
		// Boot 4 ships Kafka auto-configuration in spring-boot-kafka, not in
		// spring-kafka. Without it no @KafkaListener is ever registered.
		Class.forName("org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration");
	}

	@Test
	void everyConsumerMethodIsAKafkaListener() {
		long listeners = Arrays.stream(WtfEventConsumer.class.getDeclaredMethods())
				.filter(method -> method.isAnnotationPresent(KafkaListener.class)).count();

		assertEquals(1, listeners);
	}
}
