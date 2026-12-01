package com.salob.food_service.common.idempotency;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes inbox and idempotency-key rows older than the retention window.
 * Without this, dedupe bookkeeping grows unbounded.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyCleanupJob {

	static final int RETENTION_DAYS = 14;

	private final ProcessedEventRepository processedEventRepo;
	private final IdempotencyKeyRepository idempotencyKeyRepo;

	@Scheduled(cron = "0 0 3 * * *")
	@Transactional
	public void purgeOldRows() {
		Instant cutoff = Instant.now().minus(RETENTION_DAYS, ChronoUnit.DAYS);

		int events = processedEventRepo.deleteProcessedBefore(cutoff);
		int keys = idempotencyKeyRepo.deleteCreatedBefore(cutoff);

		if (events > 0 || keys > 0) {
			log.info("Purged {} processed event(s) and {} idempotency key(s) older than {} days", events, keys,
					RETENTION_DAYS);
		}
	}
}
