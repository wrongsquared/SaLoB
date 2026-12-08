---
description: Run deterministic verification before claiming a task is done
---

Run these in order and fix any failure:

1. `pre-commit run --all-files`
2. `pre-commit run --hook-stage pre-push --all-files`
3. `(cd backend && docker compose config -q)`
4. Targeted tests for every changed service, e.g.
   `(cd backend/services/user-service && ./gradlew test --tests '*...*')`

Pre-push already runs backend compile, OpenAPI/Zod drift, K8s render/env and
tsc. Do not skip hooks with `--no-verify`. Report which commands ran and which
failed, then fix and re-run.
