# Frontend Guidelines

## API Contracts

- Springdoc generates `contracts/<service>/openapi.json`; never hand-write specs.
- Generate Zod only with `npm run api:generate`:
  `contracts/*/openapi.json` → `src/shared/api/generated/<service>/zod.gen.ts`
  → `z.infer` aliases in `src/shared/api/types.ts`.
- Never edit `generated/*/zod.gen.ts`. `npm run api:check` fails on drift and
  runs in pre-push.
- All HTTP calls go through `src/shared/api/endpoints/*`. Only
  `src/shared/api/http.ts` calls `fetch`; components must not import `fetch` or
  `axios`.
- Endpoint functions validate responses with the generated Zod schema and throw
  `ApiError` for non-2xx responses.
- Query URLs must exactly match the generated spec paths.

## Structure

- Page files live in `src/pages/`; multi-component pages get a folder with
  `index.tsx` as entry.
- Co-locate page-specific components, hooks and helpers with the page.
- `src/components/` is for reusable UI; `src/shared/` is for cross-page,
  non-UI code.
- Keep page-only state and logic in the page folder.

## State & Data

- Props first. Use local state for local UI. Lift state only when siblings need
  it; use a scoped context if prop drilling becomes noisy.
- Zustand is for session-level state only (currently auth). Do not put page UI
  or server data in it.
- Server state belongs in TanStack Query. Never duplicate query data in global
  state.
- Derive values instead of storing them (open/closed booleans from a selected
  id, `canSubmit` from form fields).
- HomePage map/selection/wizard state lives in
  `pages/HomePage/useHomeState.ts`; do not reintroduce a global map store.
- Zustand selectors only: `useStore((s) => s.field)`.

## Query Keys

All keys live in `src/shared/api/keys.ts`:

- **`QK` (uppercase):** prefix arrays for invalidation.
- **`qk` (lowercase):** factories with params for `useQuery`.

Bounds are rounded to 2 decimals to avoid floating-point cache misses.

## Errors & Mutations

- Backend errors are RFC 9457 `application/problem+json`. API failures throw
  `ApiError`; use `getApiProblem(error)?.detail` for display and `problem.type`
  for branching. Never parse `detail` for control flow.
- MSW fixtures use the `problem()` helper so the shape matches production.
- Chain dependent calls in `mutationFn`; use `onSuccess` for invalidation and
  navigation. Save the token before calling `/users/me`.
- Components show errors via `mutation.error` or `try/catch` on `mutateAsync`.

## Design & UX

- Mobile-first; test at 375px, 768px and 1440px.
- Every view handles loading, empty and error states.
- Do not allow page zoom: `user-scalable=no, maximum-scale=1.0`; disable
  Leaflet double-click zoom.
- Prefer optimistic UI for user actions; revert on error.

## Testing

- Every UI change needs Playwright smoke coverage.
- Screenshot tests for new screens/states; `maxDiffPixels: 1000` because map
  tiles vary.
- Update baselines intentionally with
  `npx playwright test --update-snapshots`.
- Scope dialog assertions: `getByRole('dialog', { name: '...' })`.
- Prefer stable selectors such as `data-testid`.

## OneMap Search

- `GET /api/eateries/search/combined?search=...` returns
  `{ local: [...], onemap: [...] }`.
- Selecting an OneMap result calls `POST /api/eateries` with
  `{ name, address, typeId }`.
- The frontend fetches eatery types from `GET /api/eatery-types` and uses the
  first type as the default.
- The backend deduplicates by name and returns the existing eatery.

## UI & Styling

- shadCN components live in `src/components/ui/`; install only what is used.
- Use semantic Tailwind colors (`primary`, `secondary`, `accent`,
  `destructive`, `muted`); do not hardcode hex values.

## Leaflet & StrictMode

- `load` fires once; under StrictMode use `useMap()` + `useEffect` to sync on
  mount instead of relying on the event.
- Keep the navbar `sticky top-0 z-50` above the map.
- The map container is `absolute inset-0` inside a `relative` parent; add
  `isolate` to contain Leaflet panes.
