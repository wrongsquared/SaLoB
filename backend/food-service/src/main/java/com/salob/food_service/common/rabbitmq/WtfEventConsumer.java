package com.salob.food_service.common.rabbitmq;

import com.salob.food_service.api.food_entry.FoodEntryRepository;
import com.salob.food_service.common.idempotency.ProcessedEventRepository;
import com.salob.proto.common.RabbitMQConstants;
import com.salob.proto.events.VoteEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class WtfEventConsumer {
	private final ProcessedEventRepository processedEventRepo;
	private final FoodEntryRepository foodEntryRepo;

	@RabbitListener(queues = RabbitMQConstants.QUEUE_FOOD_WTF_VOTE_CAST)
	@Transactional
	public void handleVoteEvent(VoteEvent event) {
		if (processedEventRepo.insertIfAbsent(event.eventId(), RabbitMQConstants.RK_WTF_VOTE_CAST) == 0) {
			log.info("Duplicate event received, ignoring: eventId={}", event.eventId());
			return;
		}

		switch (event.voteType()) {
			case UPVOTE -> foodEntryRepo.modifyUpvoteCount(event.idOfEntryVotedOn(), 1);
			case DOWNVOTE -> foodEntryRepo.modifyDownvoteCount(event.idOfEntryVotedOn(), 1);
			case UPVOTE_REMOVED -> foodEntryRepo.modifyUpvoteCount(event.idOfEntryVotedOn(), -1);
			case DOWNVOTE_REMOVED -> foodEntryRepo.modifyDownvoteCount(event.idOfEntryVotedOn(), -1);
			case UPVOTE_TO_DOWNVOTE -> {
				foodEntryRepo.modifyUpvoteCount(event.idOfEntryVotedOn(), 1);
				foodEntryRepo.modifyDownvoteCount(event.idOfEntryVotedOn(), -1);
			}
			case DOWNVOTE_TO_UPVOTE -> {
				foodEntryRepo.modifyDownvoteCount(event.idOfEntryVotedOn(), -1);
				foodEntryRepo.modifyUpvoteCount(event.idOfEntryVotedOn(), 1);
			}
		}

		log.info("Processed VoteEvent: eventId={}, voteType={}", event.eventId(), event.voteType());
	}
}
