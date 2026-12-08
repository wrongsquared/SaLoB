# SaLoB Gotchas

Non-obvious traps, stale assumptions and known divergences. This is **not** a
spec. The sources of truth are the code, `contracts/*-openapi.json`,
the README and the AGENTS files.

## Where to look

| Need | File |
|---|---|
| Quick start / architecture summary | `README.md` |
| Agent rules (ports, K8s, deterministic checks) | `AGENTS.md`, `backend/AGENTS.md`, `frontend/AGENTS.md` |
| Backend conventions | `backend/BACKEND.md` |
| Frontend conventions | `frontend/FRONTEND.md` |
| API contract | `contracts/<service>-openapi.json` |
| WTF / confidence algorithms | `WtfRecalculationService`, `ConfidenceAlgorithm` (code) |

## Gotchas

### Env guard fails startup
`RequiredEnvGuard` runs automatically and fails before beans are created when a
`${VAR}` in `application*.yaml` is missing or blank. The message lists every
offending key and shows the `cp` command; no separate command is needed. When
adding a `${VAR}`, add it to the service's `RequiredEnvGuard.REQUIRED`; the
matching test fails if the list and YAML drift. Context tests opt out with
`app.env-guard.enabled=false`. With devtools active, a failed context can still
end with `BUILD SUCCESSFUL`; the app did not start — check for
`Application run failed`.

### Service log paths are pinned by the launcher
`application.yaml` uses a relative `logging.file.name: logs/<service>.log`, so a
misset working directory would write logs outside the service. `bootRun`
overrides both `logging.file.name` and the rolling pattern with absolute
`<service>/logs/...` paths, and `run.py` / `run_jars.py` `cd` into the service
directory. Tests write to `build/test-logs/` for both the active file and the
rolling pattern. If you add a launcher, pin the absolute path (or run with cwd =
the service directory) or logs will land in the repo root.

### Leaflet `load` fires once
Leaflet's `load` event fires once per map instance. Under React StrictMode the
component can subscribe after that event has already fired, so the handler never
runs. Use `useMap()` plus `useEffect` to sync on mount instead. Keep the map
container `absolute inset-0` inside a `relative` parent with `isolate`, and the
navbar `sticky top-0 z-50` above it.

### Generated `int64` becomes `bigint`
The Zod generator maps Java `long` to `bigint` (for example
`FoodEntryDetailedDTO.submitterTenureDays`). Formatting works, but convert before
arithmetic or JSON serialization.

### Boot 4 moved auto-configuration
- Kafka auto-config is in `spring-boot-starter-kafka`, not `spring-kafka`.
- Tracing auto-config is in `spring-boot-micrometer-tracing-opentelemetry`, not
  just the bridge.
- Tracing properties are `management.opentelemetry.tracing.export.otlp.*`, not
  `management.otlp.tracing.*`.

### Rate limiting is currently disabled
`RateLimiterConfig` uses `new RedisRateLimiter(99999, 99999, 1)`. That is
deliberate (load testing), so there is **no real rate limiting**. Production-sane
starting point: `replenishRate=60`, `burstCapacity=100`. The limiter is a Redis
token bucket keyed by client IP, shared across gateway replicas.

### `user_wtf` is evict-only
There are three `@CacheEvict("user_wtf")` declarations and **zero**
`@Cacheable("user_wtf")`. Nothing writes that cache, so the evictions are
no-ops. Either add `@Cacheable` to `UserService#getUserWtfScore` /
`getUserWtfScoreBatch`, or delete the evictions.

### Kafka publish happens after commit, without an outbox
The inbox (`processed_events` / `idempotency_keys`) is written in the same
transaction as the state change, so retries are deduplicated. But the Kafka
publish is not part of that transaction: it runs `afterCommit` and can still be
lost if the broker is unreachable. An outbox is the next step.

### Vote counts and confidence go stale
`foodEntry.confidence` has no `@CacheEvict` on vote; it expires after 10
minutes. A freshly-voted entry can show stale confidence — and therefore the
wrong consensus entry — for up to 10 minutes.

### `createEatery` does not evict the bbox cache
New eateries do not appear on the map until `eateries_bbox` expires (up to 10
minutes).

### The gateway does not enforce authentication
`SecurityConfig` is `anyExchange().permitAll()` plus a JWT resource server
(needed for `TokenRelayFilter`). Nothing is rejected. Enforcement is indirect:
controllers require `X-User-Id` and fail with `400` if absent. Consequence:
**services `:8082` / `:8083` / `:9092` / `:9093` must never be internet-reachable**,
or anyone can forge `X-User-Id`. In K8s, pair with NetworkPolicy; at minimum bind
them to loopback/local.

### ProblemDetail has two gaps
HTTP errors are RFC 9457 `application/problem+json` everywhere else. The
exceptions:

- The gateway rate-limit **429** is emitted by
  `RequestRateLimiterGatewayFilterFactory` with an empty body, because the
  filter completes the response before the error handler.
- SSE `POST /api/chat/stream` can only return ProblemDetail before the stream
  starts; mid-stream errors are SSE events, not HTTP problem bodies.

Tracked as `problem-detail-429`.

### The flag → WTF path has no producer
`WtfEventPublisher#publishFlagRaised` is never called, and no controller exposes
"flag a food entry". `FoodEntryFlag` rows come only from the seeder. The
consumer, topic and `applyFlagRaised` logic all exist, so the system *looks*
complete — but no live action ever emits `wtf.flag.raised`.

### Batch gRPC exists, but the bounds path is still N+1
`ConfidenceAlgorithm#batchFetchWtfScores` is implemented, so the old "switch to
batch" note is obsolete. The remaining N+1 risk is
`FoodEntryService#findFoodEntriesWithinBounds`, which calls
`foodEntryRepo.findById()` per row.

### The frontend has no chat UI
`ai-service` exposes `POST /api/chat/stream` (SSE) and the gateway routes
`/api/chat/**`, but nothing in `frontend/src` calls it. It is reachable only via
curl/Postman.
