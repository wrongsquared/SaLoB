package com.salob.user_service.common.kafka;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.salob.proto.common.KafkaTopics;
import com.salob.proto.events.FoodEntryFlaggedEvent;
import com.salob.proto.events.FoodEntrySubmittedEvent;
import com.salob.proto.events.VoteEvent;
import com.salob.proto.events.VoteType;
import com.salob.user_service.common.idempotency.ProcessedEventRepository;
import com.salob.user_service.common.wtf.WtfRecalculationService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WtfEventConsumerTest {

	@Mock
	private WtfRecalculationService recalculationService;
	@Mock
	private ProcessedEventRepository processedEventRepo;
	@InjectMocks
	private WtfEventConsumer consumer;

	@Test
	void vote_alreadyProcessed_isSkipped() {
		VoteEvent event = new VoteEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
				VoteType.UPVOTE);
		when(processedEventRepo.insertIfAbsent(event.eventId(), KafkaTopics.WTF_VOTE_CAST)).thenReturn(0);

		consumer.handleVote(event);

		verify(recalculationService, never()).applyVote(any());
	}

	@Test
	void vote_new_isApplied() {
		VoteEvent event = new VoteEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
				VoteType.UPVOTE);
		when(processedEventRepo.insertIfAbsent(event.eventId(), KafkaTopics.WTF_VOTE_CAST)).thenReturn(1);

		consumer.handleVote(event);

		verify(recalculationService).applyVote(event);
	}

	@Test
	void entrySubmitted_alreadyProcessed_isSkipped() {
		FoodEntrySubmittedEvent event = new FoodEntrySubmittedEvent(UUID.randomUUID(), UUID.randomUUID());
		when(processedEventRepo.insertIfAbsent(event.eventId(), KafkaTopics.WTF_ENTRY_CREATED)).thenReturn(0);

		consumer.handleEntrySubmitted(event);

		verify(recalculationService, never()).applyEntrySubmitted(any());
	}

	@Test
	void flagRaised_alreadyProcessed_isSkipped() {
		FoodEntryFlaggedEvent event = new FoodEntryFlaggedEvent(UUID.randomUUID(), UUID.randomUUID(),
				UUID.randomUUID());
		when(processedEventRepo.insertIfAbsent(event.eventId(), KafkaTopics.WTF_FLAG_RAISED)).thenReturn(0);

		consumer.handleFlagRaised(event);

		verify(recalculationService, never()).applyFlagRaised(any());
	}
}
