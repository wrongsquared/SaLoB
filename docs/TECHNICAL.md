# Technical Documentation

> **Verified against code:** 2026-11-28 (branch `docs/architecture-map`).
> If this file and the code disagree, **the code wins** — then fix this file.
> Known stale claims from earlier versions are listed in [§9](#9-known-divergences--gotchas).

---

## 1. At a Glance

### 1.1 Services and ports

| Service | HTTP | gRPC | Owns | Datastore |
|---|---|---|---|---|
| **api-gateway** | 8081 | — | routing, JWT verification, rate limiting, CORS | Redis `:6380` (rate-limit counters only) |
| **user-service** | 8082 | 9092 | users, roles, passwords, **WTF score** | PostgreSQL `:5433`, Redis `:6381`, MinIO (avatars) |
| **food-service** | 8083 | 9093 | eateries (geo), foods, entries, votes, flags, **confidence** | PostGIS `:5434`, Redis `:6382`, MinIO (photos), Kafka |
| **ai-service** | 8084 | 9091 | stateless LLM chat ("AskCox") | none |
| **shared-proto** | — | — | `.proto` contracts, event records, `KafkaTopics` | — |

K8s (`backend/k8s/`) collapses every service onto port 8080/9090 behind a `Service`.

### 1.2 The three ways services talk

| Style | Between | Why |
|---|---|---|
| **HTTP/REST** | browser → gateway → user/food/ai | public surface, human-debuggable |
| **gRPC** (sync) | food → user, ai → food | internal, chatty, strict contract, **batching** |
| **Kafka** (async) | food → user (+ food → food) | decouple side-effects from the write path |

The rule that keeps this sane: **one service owns one dataset. No one reads another service's database.** Cross-service data comes from HTTP, gRPC, or events — never SQL.

### 1.3 Auth in six steps

1. `POST /api/auth/login` → user-service checks BCrypt hash.
2. `JwtService` signs a **RS256** JWT with the RSA **private** key from `salob.p12` (classpath keystore).
3. Browser stores token, sends `Authorization: Bearer …`.
4. Gateway validates it using the **public** key fetched from `GET /.well-known/jwks.json` (cached).
5. `TokenRelayFilter` rewrites the request, injecting `X-User-Id`, `X-User-Name`, `X-User-Roles`.
6. Downstream controllers read `@RequestHeader("X-User-Id")`. They trust it.

> The private key never leaves user-service. Gateway can *verify* but never *mint*. Same model as Auth0/Google.

### 1.4 Caching in one line

Spring `@Cacheable` per service, backed by that service's **own** Redis, default **TTL 10 min**, keyed either by entity id or by a **coordinate-bucketed bbox** for map queries.

### 1.5 Events in one line

food-service publishes domain facts to **Kafka topics** (`wtf.*`); user-service and food-service consume them in **separate consumer groups** and recompute WTF / vote counters; consumers are **idempotent** because Kafka delivers *at least once*.

---

## 2. Feature → Code Trace Map

Use this to walk the code yourself. Paths are relative to `backend/`.

### 2.1 Auth & identity

| Step | File |
|---|---|
| 1 | `user-service/.../api/auth/AuthController.java` — `/api/auth/login`, `/register`, `/google` |
| 2 | `user-service/.../api/auth/AuthService.java` — username-or-email lookup, BCrypt check |
| 3 | `user-service/.../api/auth/JwtService.java` — loads `salob.p12`, signs RS256, `sub`/`username`/`roles` |
| 4 | `user-service/.../api/auth/JwksController.java` — `/.well-known/jwks.json` |
| 5 | `api-gateway/.../config/SecurityConfig.java` — reactive resource server + CORS |
| 6 | `api-gateway/.../TokenRelayFilter.java` — JWT claims → `X-User-*` headers |
| 7 | `user-service/.../api/users/UserController.java` — `GET /api/users/me` reads `X-User-Id` |

Google path: `GoogleAuthService.java` (verify Google ID token → find-or-register → mint SaLoB JWT).
Note: `LOCAL` + `GOOGLE` share an email ⇒ rejected with "use password login".

### 2.2 Map browsing

| Feature | Trace |
|---|---|
| Eatery markers | `EateryController#getEateriesWithinBounds` → `EateryService#findEateriesWithinBounds` (`@Cacheable "eateries_bbox"`, `keyGenerator = bboxKeyGenerator`) → `EateryRepository#findWithinBoundingBox` (PostGIS) |
| Cache bucketing | `api/_helpers/BboxKeyGenerator.java` — `floor(coord × 100)/100`, ~1.1 km grid |
| Food markers | `FoodEntryController#getFoodEntriesWithinBounds` → `FoodEntryService#findFoodEntriesWithinBounds` (`@Cacheable "food_entries_bbox"`) → dedupe by `(eatery, food)` keeping **max confidence** |

### 2.3 Eatery panel (consensus per food)

```
EateryController GET /api/eateries/{id}
  └─ EateryService#getEateryDetailed          ⚠ NOT cached
       ├─ eatery.getFoodEntries()             (LAZY collection)
       ├─ for each entry → ConfidenceAlgorithm#getFinalConfidence   (@Cacheable "foodEntry.confidence")
       │                     └─ batchFetchWtfScores → gRPC getUserWtfScoreBatch → user-service
       ├─ group by food label, keep highest confidence
       ├─ FoodEntryVoteRepository#findByVoterIdAndFoodEntryIdIn  (so UI knows your vote)
       └─ MinioStorageService#getPresignedUrl   (30-min photo URL)
```

### 2.4 Search

| Feature | Trace |
|---|---|
| Local eatery search | `EateryController#/search` → `EateryService#searchForEateries` (`@Cacheable "eateries_search"`) |
| Combined search | `EateryController#/search/combined` → `EateryService#searchCombined` → local + `OneMapClient#search` (external API, failures degrade to local-only) |
| Food search | `FoodController#/search` → `FoodService#searchForFood` (`@Cacheable "food_search"`) |
| Create food | `FoodController POST` → `FoodService#createFood` (`@CacheEvict allEntries`) — idempotent by name |

### 2.5 Create eatery

```
EateryController POST /api/eateries
  └─ EateryService#createEatery
       ├─ findByName → early return if exists
       ├─ OneMapClient#geocode(address) → [lat, lon] → PostGIS Point(4326)
       ├─ GooglePlacesClient#tryFindPhoto(name) → bytes → MinioStorageService#uploadBytes
       └─ eateryRepo.save            ⚠ does NOT evict "eateries_bbox"
```

### 2.6 Submit a price entry (the flagship async flow)

```
FoodEntryController POST /api/food-entries/submit  (header X-User-Id)
  └─ FoodEntryService#submitFoodEntry
       ├─ eateryRepo.getReferenceById / foodRepo.getReferenceById   (proxies, no SELECT)
       ├─ foodEntryRepo.save                                      (single INSERT)
       └─ WtfEventPublisher#publishEntryCreated
             └─ KafkaTemplate → topic "wtf.entry.created" (key = submitterId)
                  └─ consumer group user-service-wtf
                       └─ user-service WtfEventConsumer#handleEntrySubmitted
                            ├─ ProcessedEventRepository#insertIfAbsent  (INSERT ... ON CONFLICT DO NOTHING)
                            ├─ WtfRecalculationService#applyEntrySubmitted
                            │    ├─ totalSubmissions += 1
                            │    ├─ lastActivityAt = now
                            │    ├─ computeWtfScore(...)
                            │    ├─ userRepo.save
                            │    └─ @CacheEvict "user_wtf"
                            └─ throw on failure → retried, then republished to wtf.entry.created.dlq
```

### 2.7 Vote (and un-vote / switch)

```
FoodEntryController POST /api/food-entries/{id}/vote   body {isUpvote: bool|null}
  └─ FoodEntryService#castVote
       ├─ findExistingVoteProjection(voterId, entryId)
       ├─ self-vote guard: submitterId == voterId → reject
       ├─ upsertVote / deleteVote   (UK on voter_id + food_entry_id)
       └─ WtfEventPublisher#publishVoteCast(voterId, entryId, entryOwnerId, VoteType)
             └─ KafkaTemplate → topic "wtf.vote.cast" (key = entryId)
                  └─ TWO consumer groups receive it:
                       ├─ user-service-wtf  → recompute owner's WTF, touch voter's lastActivityAt
                       └─ food-service-wtf  → modifyUpvoteCount / modifyDownvoteCount on FoodEntry
```

`VoteType` covers all six transitions: `UPVOTE`, `DOWNVOTE`, `UPVOTE_REMOVED`, `DOWNVOTE_REMOVED`, `UPVOTE_TO_DOWNVOTE`, `DOWNVOTE_TO_UPVOTE`.

### 2.8 Flag an entry — ⚠️ wired end-to-end but **no producer**

- `FoodEntryFlag` entity + `FoodEntryFlagRepository` exist, but rows are only ever created by `FoodEntryFlagSeeder`.
- `WtfEventPublisher#publishFlagRaised(...)` exists with **zero call sites**.
- `user-service` *does* consume `wtf.flag.raised` (`WtfEventConsumer#handleFlagRaised` → `anomaliesFlagged += 1` → recompute).
- Net effect: the flag → WTF penalty path is fully built but **never triggered by the running application**. There is no `POST /api/food-entries/{id}/flag` endpoint.
- Do not confuse this with **eatery closure reporting**, which *is* implemented (§2.10).

### 2.9 Historical data / price chart

```
FoodEntryController GET /api/food-entries/historical-data/{id}?startDate=
  └─ FoodEntryService#getFoodEntryHistoricalData
       ├─ community entries = same (food, eatery) on the same day
       ├─ fetchUsernamesBatch → gRPC getUserDetailsBatch   (avoids N+1)
       ├─ computeDatePrices → buckets by span (≤30d daily, ≤180d weekly, else monthly),
       │                      picks highest-confidence entry per bucket
       └─ toDetailed → gRPC getUserDetails (single) + presigned food photo
```

### 2.10 Report eatery closed

`EateryController POST /{id}/report-closed` → `EateryService#reportClosed` → `EateryClosureFlagRepository` (UK `eatery_id + flagger_id`, second attempt ⇒ 409).

### 2.11 AI chat ("AskCox")

```
ai-service ChatController POST /api/chat  (SSE stream)
  └─ ChatService#streamChat
       ├─ truncate history to 12k chars (newest-first)
       ├─ Spring AI ChatClient → DeepSeek
       └─ @Tool methods the model may call:
            ├─ EateryTools#getEateriesNear      → gRPC EateryService/GetNearbyEateries (food-service)
            └─ FoodEntryTools                   → gRPC FoodEntryService/GetConsensusFoodEntry
```

### 2.12 Seeding (order-dependent)

`user-service/.../seeding/SeedDataRunner` **must** run before `food-service/.../seeding/SeedDataRunner` — food-service resolves user IDs via gRPC `GetAllUserIDs`.

---

## 3. Inter-Service Communication

### 3.1 Gateway → services (HTTP)

- Routes are **programmatic**, not YAML: `api-gateway/.../config/GatewayRoutesConfig.java`.
- `/api/auth/**`, `/api/users/**`, `/.well-known/**` → user-service
- `/api/eateries/**`, `/api/eatery-types/**`, `/api/foods/**`, `/api/food-entries/**` → food-service
- `/api/chat/**` → ai-service
- Target URIs come from env (`USER_SERVICE_URI`, …) so the same jar works locally and in K8s.

### 3.2 food-service → user-service (gRPC)

Contracts: `shared-proto/src/main/proto/user.proto`.

| RPC | Used by |
|---|---|
| `GetUserWtfScore` | single lookup (rare) |
| `GetUserWtfScoreBatch` | `ConfidenceAlgorithm#batchFetchWtfScores` — **the hot path** |
| `GetUserDetails` | `FoodEntryService#toDetailed` |
| `GetUserDetailsBatch` | `FoodEntryService#fetchUsernamesBatch` |
| `GetAllUserIDs` | food-service seeder only |

Servers: `user-service/.../api/users/UserGrpcHandler.java` (`@GrpcService`).
Batch is essential: one entry can have many voters, and confidence needs all their scores.

### 3.3 ai-service → food-service (gRPC as LLM tools)

Contracts: `eatery.proto`, `foodEntry.proto`. Servers: `food-service/.../EateryGrpcHandler.java`, `FoodEntryGrpcHandler.java`.

### 3.4 Events (Kafka)

Broker: single-node KRaft on three listeners: host `localhost:9094`, Minikube
pods `host.minikube.internal:9095`, in-network containers `kafka:29092`
(`:9092` is reserved for user-service gRPC). Data lives in the `kafka_data`
volume (`KAFKA_LOG_DIRS=/var/lib/kafka/data`). Topic names are shared in
`shared-proto/.../proto/common/KafkaTopics.java`.

| Topic | Consumer group | Consumer action |
|---|---|---|
| `wtf.entry.created` | `user-service-wtf` | `totalSubmissions += 1`, recompute WTF |
| `wtf.vote.cast` | `user-service-wtf` | update owner's up/down counts, recompute WTF, touch voter activity |
| `wtf.vote.cast` | `food-service-wtf` | update denormalized `upvoteCount`/`downvoteCount` |
| `wtf.flag.raised` | `user-service-wtf` | `anomaliesFlagged += 1`, recompute WTF |

Each topic has a matching `<topic>.dlq`. After 2 retries the record is republished there by
`DeadLetterPublishingRecoverer`. Producer uses `acks=all` and idempotence; the event key is the
entity id (submitter for entries, entry for votes, owner for flags) so updates to one entity stay
ordered within a partition.

**Idempotency:** each consumer claims the event with `ProcessedEventRepository#insertIfAbsent`
(`INSERT INTO processed_events ... ON CONFLICT (event_id) DO NOTHING`). The claim runs in the
**same transaction** as the state change, so a rollback also releases the claim. A duplicate
delivery affects 0 rows and is skipped. Rows older than 7 days are purged by a daily job.

**HTTP idempotency:** `POST /api/food-entries/submit` accepts an optional `Idempotency-Key`
header. The key is claimed in `idempotency_keys` inside the same transaction; the entry insert
and the resulting id share that transaction. Reusing a key with a different user or payload
returns `409` rather than silently discarding the request.

---

## 4. WTF Recalculation Flow

```
1. food-service publishes a domain event (entry / vote / flag).
2. A consumer in the `user-service-wtf` group consumes it from Kafka.
3. Claim the event id: `INSERT ... ON CONFLICT DO NOTHING` into `processed_events`.
4. If 0 rows were claimed, the event was already processed → skip.
5. Mutate the affected counter(s) on the target user
     ENTRY_SUBMITTED  → totalSubmissions += 1
     VOTE_CAST        → upvotesReceived / downvotesReceived  (+1/−1, per VoteType)
     FLAG_RAISED      → anomaliesFlagged += 1
6. Touch the actor's lastActivityAt (voter / flagger / submitter).
7. Recompute WTF with the formula in §5.1 and save.
8. @CacheEvict "user_wtf" for that user.
```

Design intent: **WTF is never computed on read.** Reads are cheap; writes absorb the cost. This keeps confidence queries from locking user rows.

---

## 5. Algorithms

### 5.1 User WTF score (0–100) — `WtfRecalculationService`

```
tenureScore   = min(daysSinceRegistration / TENURE_DAYS_MAX, 1) × 100
voteScore     = 50 + 50 × tanh((upvotesReceived - downvotesReceived) / VOTE_SLOPE_DIVIDER)
flagScore     = 100 × (1 - anomaliesFlagged / max(totalSubmissions, 1))
volumeScore   = min(totalSubmissions / VOLUME_SUBMISSIONS_MAX, 1) × 100

rawScore          = w₁·tenure + w₂·vote + w₃·flag + w₄·volume
activityMultiplier= 1.0 - (1.0 - ACTIVITY_MIN_MULTIPLIER) × min(daysSinceLastActivity / ACTIVITY_DECAY_DAYS, 1)
wtfScore          = clamp(rawScore × activityMultiplier, 0, 100)
```

| Constant | Default | Meaning |
|---|---|---|
| `TENURE_DAYS_MAX` | 365 | days to full tenure credit |
| `VOTE_SLOPE_DIVIDER` | 10 | tanh steepness (lower = steeper) |
| `VOLUME_SUBMISSIONS_MAX` | 20 | submissions for full volume credit |
| `W_TENURE` / `W_VOTE` / `W_FLAG` / `W_VOLUME` | 0.15 / 0.40 / 0.30 / 0.15 | weights (sum = 1) |
| `ACTIVITY_DECAY_DAYS` | 180 | inactivity until multiplier floor |
| `ACTIVITY_MIN_MULTIPLIER` | 0.5 | activity floor |

**Worked examples**

| Case | Calculation | Result |
|---|---|---|
| Brand new (0 subs, 0 votes, 0 flags) | `0.15×0 + 0.40×50 + 0.30×100 + 0.15×0 = 50`, mult 1.0 | **50** |
| Trusted veteran (365d, 20 subs, 10 up, 0 down, 0 flags) | `15 + 0.40×88 + 30 + 15 ≈ 95`, mult 1.0 | **95** |
| Penalized (0d, 5 subs, 0 up, 5 down, 3 flagged) | `0 + 0.40×27 + 0.30×40 + 0.15×25 ≈ 27` | **27** |
| Trusted but idle 200 days | `95 × (1 − 0.5×min(200/180,1)) = 95 × 0.5` | **47** |

### 5.2 Food entry confidence (0–100) — `ConfidenceAlgorithm`

```
valuePerVote   = 100 / VOTES_REQUIRED_FOR_MAX_SCORE     // 150
rawConfidence  = Σ over votes of  (isUpvote ? +1 : -1) × valuePerVote × multiplier(wtfOfVoter)

nonDecayPercent = -(ageYears²) + 100
finalConfidence = clamp(rawConfidence × nonDecayPercent / 100, 0, 100)
```

`multiplier` = Lagrange interpolation through (0 → 0.1), (50 → 1.0), (100 → 2.5).

| WTF | multiplier | Effect |
|---|---|---|
| 0 | 0.1× | vote barely counts |
| 50 | 1.0× | neutral |
| 100 | 2.5× | vote counts 2.5× |

Time decay (concave quadratic): 1 year ⇒ 99 % kept, 5 years ⇒ 75 %, 10 years ⇒ 0 %.

### 5.3 Consensus selection

Group entries by food label; the entry with the **highest confidence** is the "consensus price" shown for that food at that eatery.

---

## 6. Caching Strategy

`RedisConfig` in each service: `RedisCacheManager`, default TTL **10 minutes**, nulls not cached, values serialized with a Jackson `ObjectMapper` using **default typing** (writes `@class` into the JSON so `List<DTO>` survives the round trip).

| Cache name | Owner | Key | TTL | Invalidated by |
|---|---|---|---|---|
| `eateries_bbox` | food | `bbox:<minLat>:<maxLat>:<minLon>:<maxLon>` (0.01° bucketed) | 10 min | TTL only |
| `food_entries_bbox` | food | same bucket generator | 10 min | TTL only |
| `foodEntry.confidence` | food | entry id | 10 min | TTL only |
| `eateries_search` | food | lowercased query | 10 min | TTL only |
| `food_search` | food | query | 10 min | `@CacheEvict allEntries` on `createFood` |
| `user_wtf` | user | user id | 10 min | `@CacheEvict` on every recalc — **but nothing ever populates it** (§9.3) |

**Why bucketing matters:** the map fires a request per pan. Every pixel drag is a slightly different bbox, so without bucketing nearly every request would miss. Rounding to a 0.01° grid (~1.1 km) makes neighbouring viewports share keys. Precision loss is imperceptible; hit rate improves dramatically.

**Serialization gotcha:** return `ArrayList`, not `List.of(...)`. Jackson can deserialize `ArrayList` but not JDK internal immutable list types. This is why `findEateriesWithinBounds` and `searchForEateries` use `collect(Collectors.toCollection(ArrayList::new))`.

---

## 7. Key Data Flows

### 7.1 User pans the map
1. Frontend debounces ~300 ms → `GET /api/eateries/within-bounds?…`
2. Gateway: rate-limit check (Redis token bucket) → optional JWT → inject `X-User-Id`
3. `EateryService#findEateriesWithinBounds` → bucketed cache key
4. **Hit** → Redis. **Miss** → PostGIS `ST_Within`-style query → map rows to `EateryMapDTO` → write cache
5. Leaflet renders markers

### 7.2 User clicks an eatery
See §2.3. Cost is `O(entries × votes)` on a cold confidence cache — this is the hottest read path.

### 7.3 User submits a price
See §2.6. The HTTP response returns as soon as the INSERT commits; WTF catches up asynchronously.

### 7.4 User votes
See §2.7. Vote row + count both change; only the vote row is synchronous (counts come via the food-service consumer).

---

## 8. Cross-Cutting Infrastructure

| Concern | Where |
|---|---|
| **Config** | `spring.config.import: optional:file:.env[.properties]`; every var `${UPPER_SNAKE}`, **no defaults** → fail fast |
| **Object storage** | MinIO; DB stores only the object *key*; `MinioStorageService#getPresignedUrl` (15–30 min) |
| **Geo** | PostGIS `geometry(Point, 4326)`; `ST_Within` / `ST_DWithin` |
| **Migrations** | Flyway is **disabled** in user-service and **enabled** in food-service, but there are **no migration files** anywhere; schema comes from `ddl-auto: update` |
| **Observability** | Actuator `health,prometheus` on every service; OTLP traces to Tempo; ECS JSON logs to Loki (see §8.1) |
| **Concurrency** | `spring.threads.virtual.enabled: true` (Java 25) |
| **K8s** | `backend/k8s/` Kustomize; `secretGenerator` turns each `.env` into a Secret |

### 8.1 Observability

There are two deployments of the same stack, sharing the config files in
`backend/observability/`:

**Host dev (`docker compose`, services via `./gradlew bootRun`)**

- **Metrics** — every service exposes `/actuator/prometheus`. Prometheus scrapes
  them at `host.docker.internal:8081..8084`, plus kafka-exporter on `:9308`.
  HTTP histograms are enabled so Grafana can compute p95.
- **Traces** — Boot 4 auto-configuration lives in
  `spring-boot-micrometer-tracing-opentelemetry` (not the raw Micrometer bridge).
  Services use `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp`
  and export OTLP/HTTP to Tempo at `http://localhost:4318/v1/traces`, sampling 1.0.
- **Logs** — each service writes ECS JSON to `logs/<service>.log`. Promtail tails
  those directories into Loki; `traceId`/`spanId` are MDC fields on every line,
  and Grafana links a log line to its Tempo trace.
- **Ports** — Grafana `:3001`, Prometheus `:9090`, Loki `:3100`, Tempo
  `:3200`/`:4318`, kafka-exporter `:9308`, Kafka host listener `:9094`
  (`:9092` is user-service gRPC), ai-service gRPC `:9091`. Observability UIs and
  exporters bind to `127.0.0.1`; Grafana's example credentials are dev-only.

**Minikube (`backend/k8s/observability`)**

- Prometheus, Grafana, Loki, Tempo, kafka-exporter and Promtail are Deployments/
  DaemonSet + Services in the `default` namespace. Prometheus scrapes the app
  Services at `:8080` and the observability Services by name.
- Services export to `http://tempo:4318/v1/traces` and emit ECS JSON on stdout
  (`LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`). Promtail reads `/var/log/pods` and
  pushes to `http://loki:3100`.
- Grafana is a NodePort on `:30030`; Prometheus is ClusterIP (use
  `kubectl port-forward svc/prometheus 9090:9090`).
- kafka-exporter targets the host Kafka Minikube listener
  (`host.minikube.internal:9095`). If Kafka moves in-cluster, change it to
  `kafka:29092`.
- Apply with
  `kubectl kustomize --load-restrictor LoadRestrictionsNone backend/k8s | kubectl apply -f -`;
  the shared config files live outside the kustomization root.
- Storage is `emptyDir`, so telemetry is lost when a pod restarts. That is fine
  for Minikube but not durable. Minikube + the host Compose stack can exhaust
  host memory; stop the host observability containers and start Minikube with
  at least 4 GB when testing the in-cluster stack.

**Shared**

- **Kafka** — the hand-built `KafkaConfig` adds `MicrometerProducerListener` /
  `MicrometerConsumerListener` and enables observations on `KafkaTemplate` and
  the listener containers. That is what links the producer and consumer spans
  into one trace and emits `kafka_consumer_*` / `kafka_producer_*` metrics.
  kafka-exporter supplies `kafka_consumergroup_lag`.
- **Dashboards** — `backend/observability/grafana/dashboards/salob-observability.json`
  is provisioned with datasources; open *Dashboards → SaLoB*.
- **Limitations** — gRPC calls (food → user, ai → food) are not yet linked into
  the caller's trace (no gRPC OTel instrumentation); OTLP log export is disabled
  in favour of Loki/promtail; Promtail is upstream EOL (Grafana Alloy is the
  successor); Minikube storage is ephemeral.

---

## 9. Known Divergences & Gotchas

These are places where the older version of this document (or a reasonable assumption) is **wrong**.

### 9.1 Rate limiting is currently disabled
`RateLimiterConfig` uses `new RedisRateLimiter(99999, 99999, 1)`. That is deliberate (load testing), but it means **there is no real rate limiting right now**. Production-sane starting point: `replenishRate=60`, `burstCapacity=100`. Note the limiter is a **token bucket in Redis** keyed by client IP, shared across gateway replicas.

### 9.2 Docs said 15 min / 1 h / 1 h and an `eatery_consensus` cache
There is **no `eatery_consensus` cache** and no L3. `getEateryDetailed()` is uncached; it relies on the per-entry `foodEntry.confidence` cache. Everything else is a flat 10-minute TTL.

### 9.3 `user_wtf` is evict-only
Three `@CacheEvict("user_wtf")` declarations, **zero** `@Cacheable("user_wtf")`. Nothing ever writes that cache, so the evictions are no-ops. Either add `@Cacheable` to `UserService#getUserWtfScore`/`getUserWtfScoreBatch`, or delete the evictions. (Also: `@CacheEvict` on a *void* method runs after the tx commits — fine — but on an exception it does not run at all.)

### 9.4 Idempotency uses a transactional inbox (resolved)
Redis `SETNX` was replaced by `processed_events` / `idempotency_keys` rows written in the same
transaction as the state change, so a rollback frees the claim. Remaining gap: the Kafka
publish is not part of that transaction (no outbox pattern), so it is dispatched `afterCommit`
and can still be lost if the broker is unreachable. An outbox is the next step.

### 9.5 Vote counts and confidence go stale
`foodEntry.confidence` has no `@CacheEvict` on vote; it expires after 10 min. So a freshly-voted entry can display a stale confidence — and therefore keep the "wrong" consensus entry — for up to 10 minutes.

### 9.6 `createEatery` doesn't evict the bbox cache
New eateries won't appear on the map until `eateries_bbox` expires (up to 10 min).

### 9.7 Gateway does not enforce authentication
`SecurityConfig` is `anyExchange().permitAll()` plus a JWT resource server (needed for `TokenRelayFilter`). Nothing is *rejected*. Enforcement is indirect: controllers declare `@RequestHeader("X-User-Id")` and fail with 400 if absent. Consequence: **services `:8082`/`:8083`/`:9092`/`:9093` must never be internet-reachable**, or anyone can forge `X-User-Id`. In K8s, pair with NetworkPolicy; at minimum bind them to loopback/local.

### 9.8 Error responses use RFC 9457 ProblemDetail (resolved)
Every service returns `application/problem+json` with `type`, `title`, `status`, `detail` and `instance`, plus a top-level `traceId` (when tracing is active) and `errors[]` for validation. Type URIs are stable under `https://salob.local/problems/`. The MVC services use `GlobalHttpExceptionHandler`; the gateway wraps its own 401/403/404/500/502/503/504 responses and lets downstream ProblemDetail bodies pass through. Two known gaps: a gateway rate-limit **429** still has an empty body because the filter completes the response before the error handler, and SSE `/api/chat/stream` can only return ProblemDetail before the stream starts (mid-stream errors are SSE events).

### 9.9 Flow docs forgot the second consumer
`wtf.vote.cast` is consumed by **both** `user-service.wtf.vote-cast` and `food-service.wtf.vote-cast`. The food-service one maintains `FoodEntry.upvoteCount/downvoteCount`.

### 9.10 Batch gRPC is already done
Older notes said "should switch to `getUserWtfScoreBatch`". It is implemented in `ConfidenceAlgorithm#batchFetchWtfScores`. The remaining N+1 risk is `FoodEntryService#findFoodEntriesWithinBounds`, which does `foodEntryRepo.findById()` **per row**.

### 9.11 The flag → WTF path has no producer
`WtfEventPublisher#publishFlagRaised` is never called, and no controller exposes "flag a food entry". `FoodEntryFlag` rows come only from the seeder. The consumer, topic and `applyFlagRaised` logic all exist, so the system *looks* complete — but no live action ever emits `wtf.flag.raised`. Adding the endpoint is a one-file change if you want it.

### 9.12 The frontend has no chat UI
`ai-service` exposes `POST /api/chat/stream` (SSE) and the gateway routes `/api/chat/**`, but nothing in `frontend/src` calls it. It is reachable only via curl/Postman right now.

### 9.13 Two sources of API truth → resolved
`docs/api-spec.yaml` (hand-written) has been **deleted**. springdoc 3.0.2 is on the classpath of user-, food- and ai-service, so the live spec at `/v3/api-docs` is now the single source of truth. Committed snapshots will live in `contracts/<service>/openapi.json`.
