# Frontend Agent Rules

Read `frontend/FRONTEND.md` first — it is the frontend source of truth. This file
only adds agent-specific guardrails.

- Pin npm packages to exact versions (no `^`/`~`).
- API paths must match `contracts/<service>/openapi.json`; never hand-write a spec.
- Tests use MSW, not a live backend.
- Before claiming success:
  `npx tsc --noEmit`, then `npx vite build`, then `npx playwright test`
  (all from `frontend/`).
- New/changed screens need Playwright coverage; update screenshot baselines
  intentionally with `npx playwright test --update-snapshots`.
- State: server state in TanStack Query, cross-page UI state in Zustand with
  selectors. Query keys follow the `QK`/`qk` convention in `FRONTEND.md`.
- Only `VITE_*` values reach the browser; never put a secret there.
- Do not add a page-specific `AGENTS.md` unless it has rules that genuinely
  differ from `FRONTEND.md`. Prefer updating `FRONTEND.md`.
