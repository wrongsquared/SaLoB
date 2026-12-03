package com.salob.food_service.common.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Records that a client-supplied Idempotency-Key was already used, and which
 * resource it produced. Written in the same transaction as the resource, so a
 * rolled-back request also frees the key.
 */
@Entity
@Table(name = "idempotency_keys")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdempotencyKey {

	@Id
	@Column(name = "idempotency_key", nullable = false, updatable = false)
	private UUID idempotencyKey;

	@Column(name = "scope", nullable = false)
	private String scope;

	@Column(name = "result_id")
	private UUID resultId;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
}
