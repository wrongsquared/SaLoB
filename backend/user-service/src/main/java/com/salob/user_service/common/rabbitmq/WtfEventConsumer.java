package com.salob.user_service.common.rabbitmq;

import com.salob.proto.common.RabbitMQConstants;
import com.salob.proto.events.FoodEntryFlaggedEvent;
import com.salob.proto.events.FoodEntrySubmittedEvent;
import com.salob.proto.events.VoteEvent;
import com.salob.user_service.common.idempotency.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class WtfEventConsumer {
	private final WtfRecalculationService recalculationService;
	private final ProcessedEventRepository processedEventRepo;

	@RabbitListener(queues = RabbitMQConstants.QUEUE_USER_WTF_VOTE_CAST)
	@Transactional
	public void handleVote(VoteEvent event) {
		if (processedEventRepo.insertIfAbsent(event.eventId(), RabbitMQConstants.RK_WTF_VOTE_CAST) == 0) {
			log.info("Skipping duplicate VoteEvent: eventId={}", event.eventId());
			return;
		}

		recalculationService.applyVote(event);
		log.info("Successfully processed VoteEvent: eventId={}", event.eventId());
	}

	@RabbitListener(queues = RabbitMQConstants.QUEUE_USER_WTF_ENTRY_CREATED)
	@Transactional
	public void handleEntrySubmitted(FoodEntrySubmittedEvent event) {
		if (processedEventRepo.insertIfAbsent(event.eventId(), RabbitMQConstants.RK_WTF_ENTRY_CREATED) == 0) {
			log.info("Skipping duplicate FoodEntrySubmittedEvent: eventId={}", event.eventId());
			return;
		}

		recalculationService.applyEntrySubmitted(event);
		log.info("Successfully processed FoodEntrySubmittedEvent: eventId={}", event.eventId());
	}

	@RabbitListener(queues = RabbitMQConstants.QUEUE_USER_WTF_FLAG_RAISED)
	@Transactional
	public void handleFlagRaised(FoodEntryFlaggedEvent event) {
		if (processedEventRepo.insertIfAbsent(event.eventId(), RabbitMQConstants.RK_WTF_FLAG_RAISED) == 0) {
			log.info("Skipping duplicate FoodEntryFlaggedEvent: eventId={}", event.eventId());
			return;
		}

		recalculationService.applyFlagRaised(event);
		log.info("Successfully processed FoodEntryFlaggedEvent: eventId={}", event.eventId());
	}
}
