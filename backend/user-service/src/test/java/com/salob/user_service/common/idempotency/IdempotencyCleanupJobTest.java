package com.salob.user_service.common.idempotency;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IdempotencyCleanupJobTest {

	@Mock
	private ProcessedEventRepository processedEventRepo;
	@InjectMocks
	private IdempotencyCleanupJob job;

	@Test
	void purgesRowsOlderThanRetention() {
		when(processedEventRepo.deleteProcessedBefore(any())).thenReturn(3);

		job.purgeOldEvents();

		ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
		verify(processedEventRepo).deleteProcessedBefore(cutoff.capture());

		long ageDays = Duration.between(cutoff.getValue(), Instant.now()).toDays();
		assertTrue(ageDays >= 13 && ageDays <= 14, "cutoff should be ~14 days ago but was " + ageDays + " days");
	}
}
