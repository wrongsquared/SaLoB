package com.salob.food_service.common.kafka;

import com.salob.proto.common.KafkaTopics;
import com.salob.proto.events.FoodEntryFlaggedEvent;
import com.salob.proto.events.FoodEntrySubmittedEvent;
import com.salob.proto.events.VoteEvent;
import com.salob.proto.events.VoteType;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class WtfEventPublisher {

	private final KafkaTemplate<String, Object> kafkaTemplate;

	public void publishEntryCreated(UUID submitterId) {
		FoodEntrySubmittedEvent event = new FoodEntrySubmittedEvent(UUID.randomUUID(), submitterId);
		send(KafkaTopics.WTF_ENTRY_CREATED, submitterId.toString(), event);
	}

	public void publishVoteCast(UUID voterId, UUID entryId, UUID entryOwnerId, VoteType voteType) {
		VoteEvent event = new VoteEvent(UUID.randomUUID(), voterId, entryId, entryOwnerId, voteType);
		send(KafkaTopics.WTF_VOTE_CAST, entryId.toString(), event);
	}

	public void publishFlagRaised(UUID flaggerId, UUID entryOwnerId) {
		FoodEntryFlaggedEvent event = new FoodEntryFlaggedEvent(UUID.randomUUID(), flaggerId, entryOwnerId);
		send(KafkaTopics.WTF_FLAG_RAISED, entryOwnerId.toString(), event);
	}

	private void send(String topic, String key, Object event) {
		kafkaTemplate.send(topic, key, event).whenComplete((result, ex) -> {
			if (ex != null) {
				log.error("Failed to publish to {} (key={}): {}", topic, key, ex.getMessage(), ex);
			} else {
				log.info("Published to {} offset={} key={}", topic, result.getRecordMetadata().offset(), key);
			}
		});
	}
}
