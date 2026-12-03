---
description: Run deterministic verification before claiming a task is done
---

Run these in order and fix any failure:

1. `pre-commit run --all-files`
2. `pre-commit run --hook-stage pre-push --all-files`
3. `(cd backend && docker compose config -q)`
4. `python3 scripts/validate_k8s.py`
5. `python3 scripts/validate_k8s_env.py`
5. Targeted tests for every changed service, e.g.
   `(cd backend/services/user-service && ./gradlew test --tests '*...*')`

Do not skip hooks with `--no-verify`. Report which commands ran and which
failed, then fix and re-run.
