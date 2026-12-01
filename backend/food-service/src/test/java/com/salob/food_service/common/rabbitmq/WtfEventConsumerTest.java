package com.salob.food_service.common.rabbitmq;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.salob.food_service.api.food_entry.FoodEntryRepository;
import com.salob.food_service.common.idempotency.ProcessedEventRepository;
import com.salob.proto.common.RabbitMQConstants;
import com.salob.proto.events.VoteEvent;
import com.salob.proto.events.VoteType;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WtfEventConsumerTest {

	@Mock
	private ProcessedEventRepository processedEventRepo;
	@Mock
	private FoodEntryRepository foodEntryRepo;
	@InjectMocks
	private WtfEventConsumer consumer;

	@Test
	void duplicateVote_isIgnored() {
		VoteEvent event = new VoteEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
				VoteType.UPVOTE);
		when(processedEventRepo.insertIfAbsent(event.eventId(), RabbitMQConstants.RK_WTF_VOTE_CAST)).thenReturn(0);

		consumer.handleVoteEvent(event);

		verifyNoInteractions(foodEntryRepo);
	}

	@Test
	void newUpvote_incrementsCount() {
		UUID entryId = UUID.randomUUID();
		VoteEvent event = new VoteEvent(UUID.randomUUID(), UUID.randomUUID(), entryId, UUID.randomUUID(),
				VoteType.UPVOTE);
		when(processedEventRepo.insertIfAbsent(event.eventId(), RabbitMQConstants.RK_WTF_VOTE_CAST)).thenReturn(1);

		consumer.handleVoteEvent(event);

		verify(foodEntryRepo).modifyUpvoteCount(eq(entryId), eq(1));
	}

	@Test
	void newDownvoteRemoval_decrementsCount() {
		UUID entryId = UUID.randomUUID();
		VoteEvent event = new VoteEvent(UUID.randomUUID(), UUID.randomUUID(), entryId, UUID.randomUUID(),
				VoteType.DOWNVOTE_REMOVED);
		when(processedEventRepo.insertIfAbsent(event.eventId(), RabbitMQConstants.RK_WTF_VOTE_CAST)).thenReturn(1);

		consumer.handleVoteEvent(event);

		verify(foodEntryRepo).modifyDownvoteCount(eq(entryId), eq(-1));
		verify(foodEntryRepo, org.mockito.Mockito.never()).modifyUpvoteCount(any(), anyInt());
	}
}
