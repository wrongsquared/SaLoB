# Roadmap

## ✅ Done

### OneMap Integration (Search Augmentation)
Backend OneMap client + service + controller (search combined, dedup by name, geocode on create). Frontend autocomplete in StepEatery and homepage SearchBar. DB trigger, EateryTypeController, API spec.

### AI Assistant extracted to its own service
`ai-service` (:8084) — Spring AI + DeepSeek, SSE streaming, `@Tool` gRPC calls into food-service. Supersedes the "keep it in food-service" decision below.

### Three-level caching + gRPC batching
Bbox bucketing, per-entry confidence cache, `getUserWtfScoreBatch` / `getUserDetailsBatch` in `ConfidenceAlgorithm` and `FoodEntryService`. See `docs/TECHNICAL.md` §6.

---

## 🧭 Backlog — 2026-11 Wishlist (triaged)

Legend: **🔴 high leverage** (unblocks/measures everything else) · **🟡 worth doing** · **🟢 later / nice-to-have** · **⚠️ do with care** (interacts badly with something else)

Guiding principle for this project: *it is a learning sandbox, so breadth is the point — but measure before you optimise, and finish one vertical slice at a time.* Many items below are only worth it **because** they teach a concept; that is a legitimate reason here.

### Phase 0 — Foundation (do these first)

| Item | Verdict | Notes |
|---|---|---|
| **Observability & distributed tracing** (Prometheus → Grafana; Tempo; Loki) | 🔴 | Highest ROI on the whole list. You already expose `/actuator/prometheus` on every service. Add Micrometer Tracing + OpenTelemetry → Tempo, Loki + promtail for logs, Grafana for dashboards. **Everything below becomes measurable**, including "did the cache actually help?" |
| **Deterministic package/CVE guardrails** | 🔴 | The deterministic, centralised answer is **OSV-Scanner** (`osv-scanner` uses the OSV database, handles Gradle locks, npm lockfiles *and* container images) + **Trivy** for images. Run in CI, fail on HIGH+. Add **Renovate** (or Dependabot) with pinned versions, and keep the "no `^`/`~`" rule from AGENTS.md. This is exactly the deterministic check you were reaching for. |
| **OpenAPI → TypeScript at compile time** | 🔴 | Best idea on the list. `openapi-typescript` (types only) or `orval` (types + typed TanStack Query hooks). CI generates types from `docs/api-spec.yaml`, then `tsc --noEmit` fails on drift; add `git diff --exit-code` to catch a stale committed spec. This makes the contract *actually* enforced rather than aspirational. |
| **Tests deterministic before commit** | 🟡 | Keep fast unit tests on pre-commit, put integration/Testcontainers + Playwright on pre-push (your AGENTS.md already does compile+typecheck there). Add `--fail-fast` and pin DB/container versions so runs are reproducible. |

### Phase 1 — Correctness (fix the lies in the current design)

| Item | Verdict | Notes |
|---|---|---|
| **Idempotency: Redis vs Postgres** | 🟡 ⚠️ | Postgres is the correct source of truth: an `processed_events` row written **inside the same transaction** as the state change = at-most-once. Redis `SETNX` is only a fast pre-check. Your current version has a lost-event window (see TECHNICAL §9.4). Also: only **mutating** endpoints need it — vote, submit, flag, and any client-retried POST. Add an `Idempotency-Key` header for HTTP-level retries. GETs never need it. |
| **Cache stampede** | 🟡 | Three escalating fixes: ① `@Cacheable(sync = true)` — one line, one JVM; ② Redis `SETNX` distributed lock + double-checked read (you already have the primitive); ③ probabilistic early refresh (XFetch) so keys don't expire in lockstep. Prove it with the existing k6 script: hammer one eatery id with a 5 s TTL, count DB/gRPC calls before and after. Great portfolio artefact. |
| **Cache less, not more** | 🔴 (agree) | Your instinct is right. Caching is a complexity multiplier: every extra `@CacheEvict` is a correctness bug waiting to happen. Keep caching to the three genuinely hot reads (bbox, entry confidence, and *if you fix it* WTF). Let search be DB. Delete `user_wtf` evictions until something populates it. |
| **Standard error envelope → `ProblemDetail`** | 🟡 | You were thinking of **RFC 9457 — Problem Details for HTTP APIs**; Spring has first-class `ProblemDetail` + `ErrorResponse`. It is a **breaking API change**: update `docs/api-spec.yaml` and the frontend error handling in the same PR. Do it *before* the OpenAPI→TS pipeline so the generated types capture it. |

### Phase 2 — Scale & security (the K8s phase)

| Item | Verdict | Notes |
|---|---|---|
| **Multiple instances per service in Minikube** | 🟡 | Low friction because the services are already stateless: JWT (no sessions), Redis (shared cache + rate limiter), RabbitMQ (competing consumers). Gotchas: gRPC **client-side load balancing** needs a headless Service (or `dns:///` + round_robin); Postgres/MinIO need PVCs; in-flight SSE (`/api/chat`) needs graceful shutdown. |
| **Certificates for services** | ⚠️ | This is the real fix for your `X-User-Id` trust hole (TECHNICAL §9.7). Split it: **(a)** TLS at the gateway (cheap, correct for a demo); **(b)** **mTLS** between services via cert-manager + trust-manager — real, but the most painful item here; **(c)** SPIFFE/SPIRE — overkill. Pair (b) with NetworkPolicies. Suggest (a) now, (b) in this phase. |
| **DB single-leader replication** | ⚠️ | Genuinely interesting (streaming replication + read replicas), but it fights your read-heavy cache: replication lag makes "vote then immediately see the new count" flaky. JPA read/write splitting needs `AbstractRoutingDataSource` or a library. Do it **after** observability so you can *see* the lag, and accept eventual consistency explicitly. |
| **SonarQube** | 🟢 | Cheap via docker-compose, but with ~6 k lines it will mostly report style nits. Lower effort alternative with better signal: **SpotBugs + Error Prone** (Java) and the existing ESLint. Add SonarQube once the platform stack exists anyway. |

### Phase 3 — Breadth / experiments

| Item | Verdict | Notes |
|---|---|---|
| **RabbitMQ → Kafka** | 🟢 ⚠️ | Fine as a learning exercise, but be honest about the trade: Kafka loses your neat per-routing-key topology and DLX ergonomics; you gain partitions, replay, consumer groups, and retention. Your idempotency design transfers unchanged (still at-least-once). Best framing: **don't replace — add a Kafka path behind a Spring profile**, benchmark both, and write up the comparison. That makes it a portfolio story, not just a swap. |
| **WebSockets for live voting** | 🟢 | Design already sketched in `docs/live-voting-updates.md` (STOMP deps are installed). ⚠️ Couples to Phase 2: with multiple instances you need a broker relay (RabbitMQ STOMP plugin) or Redis pub/sub, otherwise clients on node A miss votes on node B. Worth it, but only after multi-instance. |
| **Load & durability tests + Chaos Mesh** | 🔴 | Strongest narrative on the list. Pair with idempotency: kill user-service mid-consumption and prove no double-count; partition the network and prove DLX catches poison messages. k6 scaffolding already exists in `backend/k6/`. |
| **Frontend: flicker + global state bloat** | 🟡 | Flicker is almost always unstable TanStack Query keys (new object identity per render), `isLoading` treated like `isFetching`, or images without dimensions. Fix: stabilise keys, `placeholderData: keepPreviousData`, reserve layout space. For state: TanStack Query owns *server* state, Zustand should shrink to map camera + modal flags (ADR-002 already says this — enforce it). |
| **Package upgrades** | 🟡 | Do it with Renovate + OSV-Scanner rather than by hand. Note you are on Spring Boot 4.0.x / Java 25 — bleeding edge, so expect churn; pin and upgrade in small batches with tests green. |

### Suggested order (why)

```
0. Observability + tracing      ← nothing else can be evaluated without it
   CVE + OpenAPI→TS guardrails  ← makes later refactors safe
1. Idempotency (Postgres)       ← correctness of the event flow
   Cache trim + stampede fix    ← correctness + the perf story
   ProblemDetail                ← locks the API contract before codegen
2. Multi-instance K8s           ← forces you to confront shared state
   TLS → mTLS + NetworkPolicy   ← closes the X-User-Id trust hole
   DB replication               ← consistency/lag trade-offs, once visible
3. Kafka (side-by-side)         ← comparison piece
   WebSockets                   ← needs the multi-instance plumbing
   Chaos + load tests           ← proves the whole thing
```

### Explicitly deferred / reconsidered

- **Rewriting all architecture docs now** — skipped deliberately. `docs/TECHNICAL.md` has been re-verified, but Kafka/mTLS/ProblemDetail will invalidate chunks of it. Re-reconcile at the end of each phase instead.
- **SonarQube before observability** — upside is small at this code size.
- **DB replication before caching is trimmed** — you would be optimising a read path whose caching semantics are still wrong.

---

## Bugs

### mapStore crash — "Maximum update depth exceeded"
The frontend occasionally crashes with a React error about repeated `setState` calls originating from `mapStore`. Likely a circular update loop — map events → store update → re-render → map events. Needs investigation and fix.

---

## AI Assistant (Natural Language Query)

> **Superseded (2026-11).** These decisions were made before implementation. What shipped is a
> standalone `backend/ai-service` (:8084) using Spring AI + DeepSeek with SSE streaming and `@Tool`
> gRPC calls into food-service — not the `food-service`-embedded, structured-JSON-action design below.
> Kept for the reasoning trail; see `docs/TECHNICAL.md` §2.11 for what actually exists.

### Grill-Me Q&A (2026-05-24)

**Q1: Where does the LLM call live?**
- **Decision:** Backend, inside food-service. A new microservice is overkill for an MVP — adds Gradle module, Docker container, K8s config, CI pipeline for ~100 lines of logic. Extract later if needed.

**Q2: Python vs Java?**
- **Decision:** Java with Spring AI. Avoids introducing a new runtime (Python venv, pip, WSGI). Spring AI provides `BeanOutputConverter<T>` for structured JSON→record mapping, `@Tool` function calling, retry, token tracking — all within the existing Gradle build.

**Q3: LangChain/LangGraph?**
- **Decision:** Overkill for MVP. Single-turn pattern (user message → structured action → execute → respond). Direct OpenRouter call via Spring AI `ChatClient` is simpler and has zero framework lock-in. Add LangChain later if RAG/multi-agent needed.

**Q4: Structured output schema?**
- **Decision:** Sealed interface discriminated by `action` field:
  ```java
  public sealed interface ChatResponse permits NavigateAction, QueryPriceAction, ChatMessage {}
  public record NavigateAction(String route, UUID entityId, String label) implements ChatResponse {}
  public record QueryPriceAction(String foodName, String eateryName) implements ChatResponse {}
  public record ChatMessage(String text) implements ChatResponse {}
  ```

**Q5: API shape?**
- **Decision:** `POST /api/chat` with `{ messages: [{ role, content }] }`. Response includes `{ action, data, message }`. The frontend interprets the `action` field:
  | Action | Frontend behavior |
  |---|---|
  | `navigate` | `navigate(route)` to entity page |
  | `query_price` | Display price inline in chat bubble |
  | `error` | Show error text |
  | `clarify` | Show disambiguation prompt with clickable options |

**Q6: Conversation history?**
- **Decision:** Persist in a `chat_sessions` / `chat_messages` table (not just frontend-owned). Backend reads last N messages from DB per session.

**Q7: Name→ID resolution?**
- **Decision:** Backend handles it (not the LLM). LLM outputs food/eatery names, backend chains `searchEatery → getEateryDetail → filter foodPreviews` to resolve names to IDs. Keeps the LLM dumb and the backend reliable.

**Q8: Disambiguation?**
- **Decision:** If multiple eateries match, return `{ action: "clarify", options: [...] }`. Frontend shows clickable buttons in the chat.

**Q9: Chat UI?**
- **Decision:** Floating widget (Intercom-style) in `<LeLayout>`, collapsed by default, slides up on click. No new route needed.

**Q10: Rate limiting?**
- **Decision:** Reuse API gateway rate limiting. `/api/chat` should have tighter per-user limits (costs real money per call).

**Q11: OpenRouter key?**
- **Decision:** `OPENROUTER_API_KEY` in service `.env`. Spring AI OpenAI-compatible config maps it via `spring.ai.openai.api-key=${OPENROUTER_API_KEY}`.

**Q12: Model?**
- **Decision:** `deepseek-chat` (free tier on OpenRouter). Test structured output compliance early — fall back to lenient `BeanOutputConverter` if malformed JSON is frequent.

**Q13: Streaming?**
- **Decision:** Yes for chat messages (aesthetic). Structured actions (navigate, query_price) are still dispatched as single JSON — only the `message` text field streams.

**Q14: System prompt?**
- **Decision:** Embedded as Spring `@Value` resource (`prompts/chat-system.st`). Lists available actions, JSON schema, examples. Version-controlled.

**Q15: Testing?**
- **Decision:** Mock LLM return (canned JSON), test action execution logic end-to-end. Integration tests with `@SpringBootTest` + mocked `RestClient`.

**Q16: Observability?**
- **Decision:** Log last 200 chars of input + full LLM response + resolved action + latency. Standard SLF4J.

---

## Live Voting Updates (STOMP / WebSockets)
Real-time vote fanout for food entries. Design notes live in `docs/live-voting-updates.md`.

## Touch Ups

### Map Icon Visibility
Icons are hard to see against noisy OSM tiles (especially the small 14px Lucide SVGs on eatery markers).
**Open questions:**
- Darken or blur the tile layer behind markers? (CSS `mix-blend-mode` or a semi-transparent overlay)
- Increase circle size and icon scale on hover/selected state?
- Add a subtle white stroke/shadow around the icon SVG to separate it from the background?
- Possibly reduce tile opacity globally and render a flat coloured underlay?

### Map Clustering Aesthetics
Cluster numbers are barely readable — small text on a tiny circle.
**Open questions:**
- Replace the default spider/cluster with a larger circle (e.g. 48px diameter, bold white number on dark background)?
- Show a stacked row of miniature "pins" instead of a number badge (like Google Maps clusters)?
- Customize the `MarkerClusterGroup` iconCreateFunction to render a larger circle with the count?
- Should clusters show a sum of icons (e.g. 3 small Store icons) instead of a numeric count?

---

## Eatery Closure Flow
**Description:** Two-part feature — (1) "Report as Closed" button (frontend) → `POST /api/eateries/{id}/report-closed` (already exists ✅), (2) admin review flow that aggregates closure flags, auto-closes eatery after threshold, or flags for admin review.
**Dependencies:** Admin RBAC, notification system
**Key files:** `EateryClosureFlagRepository.java`, `EateryService.reportClosed()`, admin dashboard page

## AI Food Verification
**Description:** When a user creates a new food type (not in seeded database), automatically run through AI legitimacy check. AI approves/rejects based on plausibility (e.g., "Chicken Rice at $500" → reject, "Hainanese Chicken Rice at a McDonald's" → suspicious). No human moderation — AI decision is final. No corrections suggested.
**Dependencies:** LLM provider integration (OpenAI/Anthropic), prompt engineering for food legitimacy
**Key files:** `FoodService.java` (currently has TODO for AI pipeline), `FoodController.java`

## Performance Testing

**Stack:** k6 (JS/TypeScript) → JSON output, optionally → Prometheus + Grafana

**High-volume endpoints to load-test:**
| Endpoint | Trigger | Priority |
|---|---|---|
| `GET /api/eateries/within-bounds` | Map pan/zoom (every viewport change) | 🔴 Critical |
| `GET /api/food-entries/within-bounds` | Map pan/zoom in food mode | 🔴 Critical |
| `GET /api/eateries/search` | Search bar keystroke (debounced 300ms) | 🟡 High |
| `GET /api/foods/search` | Food tag picker keystroke | 🟡 High |
| `GET /api/eateries/{id}` | Marker click → sidebar detail | 🟡 High |
| `GET /api/food-entries/historical-data/{id}` | Detail page load | 🟢 Medium |
| `POST /api/food-entries/{id}/vote` | Vote button click | 🟢 Medium |
| `POST /api/food-entries/submit` | Price submission | 🟢 Medium |

**Monitoring:**
- **Tier 1 (immediate):** k6 `--out json=results.json` → manual inspection + `k6 report` HTML
- **Tier 2 (observability stack):** Add Prometheus + Grafana to `docker-compose.yaml`, k6 `--out experimental-prometheus-rw`, pre-built dashboards
- **k6 checks:** p95 latency < 500ms, error rate < 1%, no request timeouts

**Setup needed:**
- `backend/k6/` directory for test scripts
- `POST /api/auth/login` or direct token injection for authenticated endpoints (vote, submit)
- Prometheus + Grafana services in `docker-compose.yaml` (optional, Tier 2)

## Settings Page
**Description:** User profile editing, preferences, notification settings. Deferred from MVP.
**Dependencies:** Auth flow completion, user profile endpoints
