package com.salob.user_service.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;

class KafkaConfigTest {

	@Test
	void declaresEveryWtfTopicAndItsDeadLetter() {
		Set<String> names = Arrays.stream(KafkaConfig.wtfTopicDefinitions()).map(NewTopic::name)
				.collect(Collectors.toSet());

		assertEquals(Set.of("wtf.entry.created", "wtf.vote.cast", "wtf.flag.raised", "wtf.entry.created.dlq",
				"wtf.vote.cast.dlq", "wtf.flag.raised.dlq"), names);
	}
}
