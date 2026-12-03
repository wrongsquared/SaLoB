# Frontend Agent Rules

Read `frontend/FRONTEND.md` first. This file adds agent-specific guardrails.

- Pin npm packages to exact versions (no `^`/`~`).
- API shapes come from `contracts/*/openapi.json` and the generated Zod files.
  Never hand-write a spec or edit `src/shared/api/generated/**`.
- Tests use MSW, not a live backend.
- Before claiming success: run the hooks, then `npx tsc --noEmit`,
  `npx vite build`, and `npx playwright test`.
  Update screenshot baselines intentionally with
  `npx playwright test --update-snapshots`.
- Only `VITE_*` values reach the browser; never put a secret there.
- Do not add page-specific `AGENTS.md` files; update `FRONTEND.md`.
