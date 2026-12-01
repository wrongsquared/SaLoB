package com.salob.user_service.common.idempotency;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes inbox rows older than the retention window. Without this, dedupe
 * bookkeeping grows unbounded.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyCleanupJob {

	static final int RETENTION_DAYS = 14;

	private final ProcessedEventRepository processedEventRepo;

	@Scheduled(cron = "0 0 3 * * *")
	@Transactional
	public void purgeOldEvents() {
		Instant cutoff = Instant.now().minus(RETENTION_DAYS, ChronoUnit.DAYS);
		int deleted = processedEventRepo.deleteProcessedBefore(cutoff);
		if (deleted > 0) {
			log.info("Purged {} processed event(s) older than {} days", deleted, RETENTION_DAYS);
		}
	}
}
