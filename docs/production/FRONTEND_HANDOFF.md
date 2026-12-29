# FoodWise — Frontend Developer Handoff

Use this guide alongside:
- [API_CONTRACT.md](API_CONTRACT.md) — exact endpoints, fields, validation, and error codes.
- [ENTITY.md](ENTITY.md) — domain entities, enums, and business rules.
- [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) — high-level runtime and AI flows.

---

## 1. Prerequisites & Base URL

- Configure `NEXT_PUBLIC_API_BASE_URL` for the backend base URL (local default: `http://localhost:8080`, production: `https://` backend URL with no trailing slash).
- **CORS:** Configured in `SecurityConfig` via `CORS_ALLOWED_ORIGINS` (comma-separated, `allowCredentials=false`). Include `http://localhost:3000` for local Next.js dev and the deployed Cloudflare Workers origin (`https://foodwise.<account-subdomain>.workers.dev`) in production.
- **Health Endpoint:** `GET /actuator/health` and `GET /actuator/info` are publicly exposed with `show-details=never`.

---

## 2. Authentication & Token Handling

1. `POST /api/auth/register` creates the organization and user atomically. It does **not** return a JWT.
2. `POST /api/auth/login` returns `data.accessToken` (`tokenType: "Bearer"`, `expiresIn: 3600`) and `data.user` (`id`, `fullName`, `email`, `organizationId`, `organizationName`).
3. Send `Authorization: Bearer <accessToken>` on all protected endpoints.
4. On `401 Unauthorized`, clear the stored session (`foodwise_session` in `sessionStorage`) and redirect to `/auth?mode=login` (there is no refresh token endpoint).
5. **Never** send `organizationId` in core API requests; the backend derives it from the JWT.

---

## 3. Complete Frontend Workflow Sequence

```text
1. POST /api/auth/register                  → creates User + Organization
2. POST /api/auth/login                     → returns accessToken + user (incl. organizationName)
3. POST /api/dishes                         → creates Main Course dishes (save dishId)
4. GET  /api/dishes?active=true             → populates menu picker
5. POST /api/events                         → creates Event (save eventId)
6. GET  /api/events?page=0&size=20          → lists org events (paginated, sorted eventDate DESC, id DESC)
7. POST /api/events/{eventId}/dishes        → attaches dishes (save eventDishId)
8. POST /api/events/{eventId}/predictions   → generates Gemini prediction (save predictionId)
9. GET  /api/events/{eventId}/predictions/latest → displays latest prediction
10. PUT /api/events/{eventId}/feedback      → submits post-event actuals (pass expectedFeedbackRevision: 0)
11. GET /api/historical-records             → displays ML-ready historical records
```

### Implemented Frontend Routes (`frontend/app/`)

- `/` — Landing page & estimator (`FoodWiseLanding`)
- `/auth` — Login & organization registration (`AuthView`, dynamic `searchParams`)
- `/dashboard` — Authenticated overview, KPI cards, and paginated backend-backed event list
- `/dishes` — Main Course catalog CRUD / archive
- `/events/new` — Create event form
- `/events/[id]` — Event detail, dish attachment/removal, cancel action (skeleton title while loading)
- `/events/[id]/predictions` — Generate & view latest Gemini forecast (skeleton title while loading)
- `/events/[id]/feedback` — Post-event feedback with optimistic locking (skeleton title while loading)
- `/history` — Paginated historical consumption records

---

## 4. Key UI & Integration Rules

- **Two Response Envelopes:**
  - `/api/auth/**` wraps responses in `ApiResponse<T>` (`{ success, message, data, errors }`).
  - Core endpoints (`/api/dishes`, `/api/events`, `/api/historical-records`) return DTOs directly on success and `CoreErrorResponse` (`{ timestamp, status, code, message, details }`) on error.
- **Dish Updates (`PUT /api/dishes/{id}`):** Always include `active` (boolean) and `defaultUnit` (required).
- **Main Course Only:** Only `MAIN_COURSE` dishes are managed individually. Starters, desserts, beverages, salads, accompaniments, and other items are integer counts (`plannedOtherCategoryCounts` / `actualOtherCategoryCounts`).
- **Optimistic Locking on Feedback:** Pass `expectedFeedbackRevision` from `GET /api/events/{eventId}/feedback` (starts at `0`). On `409 FEEDBACK_REVISION_CONFLICT`, reload feedback and retry.
- **Prediction Latency:** `POST /api/events/{eventId}/predictions` calls Google Gemini synchronously (timeout `15s`). Show a loading state and handle `409 PREDICTION_CONTENTION` (respect `Retry-After: 2`).
- **Pagination:** `GET /api/events` uses 0-based `page` and `size` (`1..500`, default `20`); `GET /api/historical-records` uses 0-based `page` and `size` (`1..500`, default `50`).
- **Package Manager Note:** `frontend/package.json` declares `pnpm@12.3.4` (`pnpm-lock.yaml` is currently stale), while CI uses `npm ci` against `frontend/package-lock.json`.

---

## 5. APIs Not Implemented

- No refresh token, logout, forgot-password, or profile update endpoints.
- No organization update or multi-user invite endpoints.
- No dish delete endpoint (use `PUT /api/dishes/{id}` with `active: false` to archive).
- No OpenAPI/Swagger UI endpoint.

---

## 6. Integration Checklist

- [ ] Base URL configured via env var and proxied for CORS.
- [ ] Auth wrapper handles `ApiResponse<T>` vs `CoreErrorResponse`.
- [ ] Bearer token attached to all core requests; `401` redirects to login.
- [ ] Enum dropdowns match [ENTITY.md](ENTITY.md) Section C exactly.
- [ ] Prediction button disables during in-flight request (15s timeout).
- [ ] Feedback form tracks `expectedFeedbackRevision` and handles `409` conflicts.
