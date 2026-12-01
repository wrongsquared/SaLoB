package com.salob.food_service.common.idempotency;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {

	/**
	 * Atomically claims an event id.
	 *
	 * @return 1 if this caller won the claim, 0 if the event was already processed.
	 */
	@Modifying
	@Query(value = """
			INSERT INTO processed_events (event_id, event_type, processed_at)
			VALUES (:eventId, :eventType, now())
			ON CONFLICT (event_id) DO NOTHING
			""", nativeQuery = true)
	int insertIfAbsent(@Param("eventId") UUID eventId, @Param("eventType") String eventType);

	@Modifying
	@Query("DELETE FROM ProcessedEvent p WHERE p.processedAt < :cutoff")
	int deleteProcessedBefore(@Param("cutoff") Instant cutoff);
}
