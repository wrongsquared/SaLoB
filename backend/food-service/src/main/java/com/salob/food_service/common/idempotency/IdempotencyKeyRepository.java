package com.salob.food_service.common.idempotency;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, UUID> {

	/**
	 * Atomically claims an idempotency key.
	 *
	 * @return 1 if this caller won the claim, 0 if the key was already used.
	 */
	@Modifying
	@Query(value = """
			INSERT INTO idempotency_keys (idempotency_key, scope, created_at)
			VALUES (:idempotencyKey, :scope, now())
			ON CONFLICT (idempotency_key) DO NOTHING
			""", nativeQuery = true)
	int insertIfAbsent(@Param("idempotencyKey") UUID idempotencyKey, @Param("scope") String scope);

	@Modifying
	@Query("UPDATE IdempotencyKey k SET k.resultId = :resultId WHERE k.idempotencyKey = :idempotencyKey")
	int setResultId(@Param("idempotencyKey") UUID idempotencyKey, @Param("resultId") UUID resultId);

	@Modifying
	@Query("DELETE FROM IdempotencyKey k WHERE k.createdAt < :cutoff")
	int deleteCreatedBefore(@Param("cutoff") Instant cutoff);
}
