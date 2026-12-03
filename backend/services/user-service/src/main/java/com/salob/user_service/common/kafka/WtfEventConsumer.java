package com.salob.user_service.common.kafka;

import com.salob.proto.common.KafkaTopics;
import com.salob.proto.events.FoodEntryFlaggedEvent;
import com.salob.proto.events.FoodEntrySubmittedEvent;
import com.salob.proto.events.VoteEvent;
import com.salob.user_service.common.idempotency.ProcessedEventRepository;
import com.salob.user_service.common.wtf.WtfRecalculationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Kafka consumers for WTF-affecting events. Offsets are committed by the
 * container only after the listener returns, so a thrown exception retries the
 * record; the inbox claim makes redelivery harmless.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WtfEventConsumer {

	private final WtfRecalculationService recalculationService;
	private final ProcessedEventRepository processedEventRepo;

	@KafkaListener(topics = KafkaTopics.WTF_VOTE_CAST, groupId = KafkaTopics.GROUP_USER_SERVICE)
	@Transactional
	public void handleVote(VoteEvent event) {
		if (processedEventRepo.insertIfAbsent(event.eventId(), KafkaTopics.WTF_VOTE_CAST) == 0) {
			log.info("Skipping duplicate VoteEvent: eventId={}", event.eventId());
			return;
		}

		recalculationService.applyVote(event);
		log.info("Successfully processed VoteEvent: eventId={}", event.eventId());
	}

	@KafkaListener(topics = KafkaTopics.WTF_ENTRY_CREATED, groupId = KafkaTopics.GROUP_USER_SERVICE)
	@Transactional
	public void handleEntrySubmitted(FoodEntrySubmittedEvent event) {
		if (processedEventRepo.insertIfAbsent(event.eventId(), KafkaTopics.WTF_ENTRY_CREATED) == 0) {
			log.info("Skipping duplicate FoodEntrySubmittedEvent: eventId={}", event.eventId());
			return;
		}

		recalculationService.applyEntrySubmitted(event);
		log.info("Successfully processed FoodEntrySubmittedEvent: eventId={}", event.eventId());
	}

	@KafkaListener(topics = KafkaTopics.WTF_FLAG_RAISED, groupId = KafkaTopics.GROUP_USER_SERVICE)
	@Transactional
	public void handleFlagRaised(FoodEntryFlaggedEvent event) {
		if (processedEventRepo.insertIfAbsent(event.eventId(), KafkaTopics.WTF_FLAG_RAISED) == 0) {
			log.info("Skipping duplicate FoodEntryFlaggedEvent: eventId={}", event.eventId());
			return;
		}

		recalculationService.applyFlagRaised(event);
		log.info("Successfully processed FoodEntryFlaggedEvent: eventId={}", event.eventId());
	}
}
