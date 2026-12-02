# Backend Agent Rules

Read `backend/BACKEND.md` first — it is the backend source of truth. This file
only adds agent-specific guardrails.

## Build

- After any `shared-proto` change: `cd backend/shared-proto && ./gradlew publishToMavenLocal`
  before compiling a service.
- Use the per-service wrapper (`backend/<service>/gradlew`), never a global Gradle.
- After **any** dependency change, regenerate the lockfile and checksums:
  `./gradlew --write-verification-metadata sha256 assemble testClasses spotlessCheck --write-locks`
  (skip `spotlessCheck` for `ai-service`; it is not in the pre-commit formatter).
- Boot 4 splits auto-configuration out of the obvious library:
  - Kafka: `spring-boot-starter-kafka`, not `spring-kafka`.
  - Tracing: `spring-boot-micrometer-tracing-opentelemetry`, not just the bridge.
  - Tracing properties: `management.opentelemetry.tracing.export.otlp.*`, not
    `management.otlp.tracing.*`.

## Runtime

- Seed order is strict: `user-service` before `food-service` (food seeds via user gRPC).
- Ports and the host-port table live in the root `AGENTS.md`.
- Kafka: host services use `localhost:9094`; Minikube pods use
  `host.minikube.internal:9095`; in-network containers use `kafka:29092`.
- Kafka topics: `wtf.entry.created`, `wtf.vote.cast`, `wtf.flag.raised` (+ `.dlq`);
  groups `user-service-wtf`, `food-service-wtf`.
- Observability is a host Docker Compose stack. Services write ECS JSON to
  `<service>/logs/<service>.log` for Promtail. In-cluster tracing is disabled
  until the LGTM stack is deployed in-cluster.

## Kubernetes (secondary path)

The primary dev path is host `bootRun` + Compose. Minikube is secondary.

```bash
# 1. jars
(cd backend/<service> && ./gradlew bootJar)

# 2. image (context is the service directory)
docker build -t <service>:1.0 backend/<service>

# 3. make it visible to the Minikube node
minikube image load <service>:1.0
# or: eval "$(minikube docker-env)" before docker build

# 4. secrets + manifests
cp backend/k8s/<service>/.env.example backend/k8s/<service>/.env
cp backend/k8s/observability/.env.example backend/k8s/observability/.env
# Shared configs live in backend/observability; kustomize needs the flag.
kubectl kustomize --load-restrictor LoadRestrictionsNone backend/k8s | kubectl apply -f -

# 5. static :1.0 tag -> force a new pod
kubectl rollout restart deployment/<service>
kubectl rollout status deployment/<service>
```

- `imagePullPolicy: Never` means `docker build` alone is **not** enough;
  `minikube image load` (or building inside `minikube docker-env`) is required.
- Applying manifests updates Secrets, but pods do not restart on Secret changes.
  Restart the deployment after env changes.
- Render/validate manifests with `python3 scripts/validate_k8s.py`. It copies
  `.env.example` files into a temp tree, so it never creates real secrets.
- Check env drift with `python3 scripts/validate_k8s_env.py`: it compares every
  `${UPPER_SNAKE}` in `application.yaml` against `backend/k8s/<svc>/.env.example`.
  This is what catches missing `AI_SERVICE_URI`, `GOOGLE_CLIENT_ID`,
  `GOOGLE_PLACES_API_KEY`, etc. before a pod crash-loops.
- In-cluster observability lives in `backend/k8s/observability`: Prometheus,
  Grafana (NodePort `30030`), Loki, Tempo, kafka-exporter and Promtail.
  Services export OTLP to `http://tempo:4318/v1/traces`; Promtail reads
  `/var/log/pods`. Storage is `emptyDir`, so it is ephemeral.
- `kafka-exporter` targets the host Kafka Minikube listener
  (`host.minikube.internal:9095`). If Kafka moves in-cluster, change it to
  `kafka:29092`.
- Minikube + the host Compose stack can exhaust the host. Stop the host
  observability containers and start Minikube with enough memory:
  `(cd backend && docker compose stop grafana prometheus loki tempo promtail kafka-exporter)`
  then `minikube start --memory=4096`.
- Inspect with `kubectl get pods`, `kubectl logs`, and
  `minikube service grafana` (or `kubectl port-forward svc/prometheus 9090:9090`).

## Tests

- Run targeted tests for the service you changed; the full suite belongs in CI.
- Kafka consumers have unit-level guards only (`KafkaConfigTest`,
  `WtfEventConsumerTest`); broker-backed produce/consume is deferred to the
  chaos/load phase.
- Do not add a per-service `AGENTS.md` unless that service has rules that truly
  differ from this file and `BACKEND.md`. Prefer updating `BACKEND.md`.
