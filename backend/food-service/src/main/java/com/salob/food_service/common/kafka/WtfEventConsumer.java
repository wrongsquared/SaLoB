package com.salob.food_service.common.kafka;

import com.salob.food_service.api.food_entry.FoodEntryRepository;
import com.salob.food_service.common.idempotency.ProcessedEventRepository;
import com.salob.proto.common.KafkaTopics;
import com.salob.proto.events.VoteEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Maintains the denormalised vote counters on FoodEntry. Runs in its own
 * consumer group so it receives the same vote events as user-service.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WtfEventConsumer {

	private final ProcessedEventRepository processedEventRepo;
	private final FoodEntryRepository foodEntryRepo;

	@KafkaListener(topics = KafkaTopics.WTF_VOTE_CAST, groupId = KafkaTopics.GROUP_FOOD_SERVICE)
	@Transactional
	public void handleVoteEvent(VoteEvent event) {
		if (processedEventRepo.insertIfAbsent(event.eventId(), KafkaTopics.WTF_VOTE_CAST) == 0) {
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
