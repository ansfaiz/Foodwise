# FoodWise — Frontend API Integration Plan

> **ARCHIVED / HISTORICAL:** This pre-implementation plan has been completed and is preserved for lineage only. For current canonical documentation, see [docs/production/FRONTEND_HANDOFF.md](../production/FRONTEND_HANDOFF.md) and [docs/production/API_CONTRACT.md](../production/API_CONTRACT.md).
> **Original Scope:** Next.js frontend (`frontend/`) integrating with the Spring Boot backend (`backend/`, deployed on Render).  
> **Backend Base URL:** `NEXT_PUBLIC_API_BASE_URL` (placeholder: `[PASTE YOUR RENDER BACKEND URL HERE]`)  
> **Note on `ml-service/`:** Intentionally empty; forecasting is handled by the backend via Gemini (`spring-ai` + historical context retrieval from TiDB).

---

## 1. Documentation vs. Backend Implementation Inconsistencies

| Area | Documentation (`docs/production/`) | Actual Backend Implementation | Impact / Action |
|---|---|---|---|
| **CORS** | `FRONTEND_HANDOFF.md` says *"The backend does not currently configure CORS"* and tells frontend to rely on a dev proxy. | `SecurityConfig.java` **does** configure CORS via `app.cors.allowed-origins` (`CORS_ALLOWED_ORIGINS`), default **`http://localhost:5173`** (Vite). `allowCredentials=false`, methods `GET,POST,PUT,PATCH,DELETE,OPTIONS`, headers `Authorization,Content-Type,Accept`. | Set `CORS_ALLOWED_ORIGINS` on Render to include the deployed Next.js URL and `http://localhost:3000` for local dev (or use a Next.js rewrite proxy). |
| **Health endpoint** | `FRONTEND_HANDOFF.md` says *"No `/actuator/health` ... endpoint"*. | `SecurityConfig.java` and `application.properties` expose **`GET /actuator/health`** and **`GET /actuator/info`** publicly (`show-details=never`). | Safe to use for Render health checks / uptime indicators. |
| **OpenAPI / Swagger** | Docs say not generated. | Confirmed: no `springdoc-openapi` in `backend/pom.xml`. | Maintain hand-typed TypeScript interfaces derived from backend DTOs. |
| **Auth vs. Core envelopes** | Consistent across docs. | Confirmed: `/api/auth/**` returns `ApiResponse<T>` (`{ success, message, data, errors }`); core endpoints return raw DTOs on success and `CoreErrorResponse` on error. Note: `RateLimitFilter` also follows this split (`429`). | API client must unwrap `ApiResponse<T>` only for `/api/auth/**`. |
| **Missing `GET /api/events`** | `FRONTEND_HANDOFF.md` notes no list endpoint. | Confirmed in `EventController.java`: only `POST /api/events`, `GET /api/events/{id}`, `PUT /api/events/{id}`, `POST /api/events/{id}/cancel`, `POST /api/events/{id}/dishes`, `DELETE /api/events/{id}/dishes/{eventDishId}`. | Frontend must store created event IDs client-side (or ask backend to add `GET /api/events`). |

---

## 2. Existing Frontend Audit & Mismatches

### Current Frontend Stack (`frontend/package.json`)
- **Framework:** Next.js `16.4.6` (App Router), React `19`, TypeScript `5.7.3`
- **Styling:** Tailwind CSS `4.3.3`, `tw-animate-css`, `@base-ui/react`, `shadcn`, `lucide-react`, `framer-motion`
- **Existing routes:** `/` (`FoodWiseLanding`), `/auth` (`AuthView`)
- **Config:** `next.config.mjs` has no `rewrites()` and sets `typescript: { ignoreBuildErrors: true }`.

### Bugs / Mismatches Found in Existing Auth Flow
1. **Login response envelope mismatch (`components/auth-view.tsx`):**
   - `handleLoginSubmit` checks `data?.accessToken` and `data?.user` at the top level.
   - Backend `POST /api/auth/login` returns `ApiResponse<AuthResponse>`: `{ success, message, data: { accessToken, tokenType, expiresIn, user }, errors }`.
   - **Impact:** Login will always fail with `"Invalid email or password"` even on `200 OK`.
2. **Invalid `OrganizationType` option (`components/auth-view.tsx`):**
   - Frontend includes `{ value: 'Hotel', label: 'Hotel' }`.
   - Backend `OrganizationType.java` only accepts: `RESTAURANT`, `CATERING`, `BANQUET_HALL`, `EVENT_ORGANIZER`, `OTHER`.
   - **Impact:** Selecting `Hotel` causes a `400` deserialization error.
3. **Hardcoded relative fetch URLs (`components/auth-view.tsx`):**
   - Uses `fetch('/api/auth/register')` and `fetch('/api/auth/login')` with no base URL config or Next.js rewrite proxy.
4. **Type mismatch in `AuthUser` (`components/auth-context.tsx`):**
   - `id` and `organizationId` are typed as `string`, while backend `AuthResponse.UserSummary` returns `Long` (JSON `number`).
5. **UI-only Google OAuth button (`components/auth-view.tsx`):**
   - Backend has no OAuth endpoints; remove, hide behind a feature flag, or clearly mark as unavailable.
6. **In-memory-only JWT (`components/auth-context.tsx`):**
   - Token is stored strictly in React state (no `localStorage`). Refreshing the page clears the session. Keep in-memory or add optional `sessionStorage` depending on UX preference.

### Missing Frontend Pages & Features Required by Backend
- `/dashboard` (or `/app`) — authenticated shell & navigation
- `/dishes` — Dish catalog (`GET /api/dishes`, `POST /api/dishes`, `PUT /api/dishes/{id}` including archive via `active: false`)
- `/events/new` — Create event form (`POST /api/events`)
- `/events/[id]` — Event detail, edit, cancel, attach/remove dishes
- `/events/[id]/predictions` — Generate Gemini prediction (`POST`) & view latest (`GET /latest`)
- `/events/[id]/feedback` — Post-event feedback form with `expectedFeedbackRevision` optimistic locking (`GET` / `PUT`)
- `/history` — Paginated historical consumption records (`GET /api/historical-records`)
- Live connection for `FoodWiseEstimator` (currently uses hardcoded illustrative numbers on `/`)

---

## 3. Complete Backend API Endpoint Mapping

Base URL: `${NEXT_PUBLIC_API_BASE_URL}`  
All protected endpoints require: `Authorization: Bearer <accessToken>` and `Content-Type: application/json` (for request bodies).  
**Never** send `organizationId` in core API requests; the backend derives it from the JWT.

| Module | Method | Path | Auth | Success | Request Body | Response Body |
|---|---|---|---|---|---|---|
| Auth | `POST` | `/api/auth/register` | Public | `201` | `RegisterRequest` | `ApiResponse<RegisterResponse>` |
| Auth | `POST` | `/api/auth/login` | Public | `200` | `LoginRequest` | `ApiResponse<AuthResponse>` |
| Dishes | `POST` | `/api/dishes` | Bearer | `201` | `CreateDishRequest` | `DishResponse` |
| Dishes | `GET` | `/api/dishes?active={bool}` | Bearer | `200` | — | `DishResponse[]` |
| Dishes | `PUT` | `/api/dishes/{id}` | Bearer | `200` | `UpdateDishRequest` | `DishResponse` |
| Events | `POST` | `/api/events` | Bearer | `201` | `EventUpsertRequest` | `EventDetailResponse` |
| Events | `GET` | `/api/events/{id}` | Bearer | `200` | — | `EventDetailResponse` |
| Events | `PUT` | `/api/events/{id}` | Bearer | `200` | `EventUpsertRequest` | `EventDetailResponse` |
| Events | `POST` | `/api/events/{id}/cancel` | Bearer | `200` | — | `EventDetailResponse` |
| Events | `POST` | `/api/events/{id}/dishes` | Bearer | `201` | `AddEventDishesRequest` | `AddEventDishesResponse` |
| Events | `DELETE` | `/api/events/{id}/dishes/{eventDishId}` | Bearer | `200` | — | `RemoveEventDishResponse` |
| Predictions | `POST` | `/api/events/{eventId}/predictions` | Bearer | `201` | — | `PredictionResponse` |
| Predictions | `GET` | `/api/events/{eventId}/predictions/latest` | Bearer | `200` | — | `PredictionResponse` |
| Feedback | `GET` | `/api/events/{eventId}/feedback` | Bearer | `200` | — | `FeedbackResponse` |
| Feedback | `PUT` | `/api/events/{eventId}/feedback` | Bearer | `200` | `FeedbackPatchRequest` | `FeedbackResponse` |
| History | `GET` | `/api/historical-records` | Bearer | `200` | Query params | `HistoricalRecordPageResponse` |
| Health | `GET` | `/actuator/health` | Public | `200` | — | Actuator JSON (`status: UP`) |
| Health | `GET` | `/actuator/info` | Public | `200` | — | Actuator JSON |

**Total:** 16 business endpoints + 2 public Actuator endpoints.

---

## 4. Key Request & Response Schemas

### Auth Envelope (`ApiResponse<T>`)
```ts
interface ApiResponse<T> {
  success: boolean
  message: string
  data: T | null
  errors: Record<string, string> | null
}
```

### Core Error Envelope (`CoreErrorResponse`)
```ts
interface CoreErrorResponse {
  timestamp: string
  status: number
  code: string
  message: string
  details?: Record<string, unknown>
}
```

### `POST /api/auth/register` — `RegisterRequest`
```ts
interface RegisterRequest {
  fullName: string // 2–100 trimmed chars
  email: string // valid email, trimmed + lowercased
  password: string // 8–72 UTF-8 bytes, NOT trimmed
  organization: {
    organizationName: string // 2–150
    organizationType: 'RESTAURANT' | 'CATERING' | 'BANQUET_HALL' | 'EVENT_ORGANIZER' | 'OTHER'
    addressLine: string // 3–200
    city: string // 2–100
    state?: string // max 100
    postalCode?: string // max 20
    country: string // ISO 3166-1 alpha-2, uppercased
  }
}
```
Side effect: creates org + user atomically. Does **not** return a JWT.

### `POST /api/auth/login` — `AuthResponse` (inside `ApiResponse.data`)
```ts
interface AuthResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number // default 3600
  user: {
    id: number
    fullName: string
    email: string
    organizationId: number
  }
}
```

### Dishes (`/api/dishes`)
- `CreateDishRequest`: `name` (1–120), `category` (optional, must be `MAIN_COURSE`), `foodType`, `tasteTags?` (max 20, ≤32 chars), `defaultUnit` (`KG` | `L` | `PIECE`), `standardPortionQty?` (≥0), `description?` (≤500).
- `UpdateDishRequest`: same + `active: boolean` (required). `defaultUnit` cannot change once referenced by an event (`409 DEFAULT_UNIT_LOCKED`).

### Events (`/api/events`)
- `EventUpsertRequest`: `name`, `eventDate` (`YYYY-MM-DD`), `eventType`, `mealType`, `servingStyle`, `isFestivalOrHoliday`, `expectedGuestCount` (≥1), `notes?`, `plannedOtherCategoryCounts` (`starterCount`, `dessertCount`, `beverageCount`, `saladCount`, `accompanimentCount`, `otherCount`, all int ≥0).
- `AddEventDishesRequest`: `{ dishes: [{ dishId, plannedPortionQty?, notes?, unplanned?, unit? }] }`.

### Predictions (`/api/events/{eventId}/predictions`)
- Synchronous Gemini call (backend timeout `15000ms`). Disable button while pending.
- Returns `PredictionResponse` with `id`, `version`, `isLatest`, `status`, `stale`, `predictionBasis`, `historicalRecordsUsed`, `expectedGuestCount`, `overallConfidence`, `modelName`, `promptVersion`, `generatedAt`, `items[]`.

### Feedback (`/api/events/{eventId}/feedback`)
- `FeedbackPatchRequest` requires `expectedFeedbackRevision` (integer ≥0, starts at `0`).
- Explicit presence semantics: omitted fields remain unchanged; explicit `null` clears them.
- Returns `409 FEEDBACK_REVISION_CONFLICT` if revision is stale.

### Historical Records (`/api/historical-records`)
- Query params: `mlEligibleOnly` (`false`), `requirePredictionLineage` (`false`), `dishId`, `fromDate`, `toDate`, `page` (`0`), `size` (`50`, range `1..500`).
- Returns `{ page, size, totalElements, content: HistoricalRecordDto[] }`.

---

## 5. Authentication Flow (JWT)

```text
1. Register:  POST /api/auth/register → 201 ApiResponse<RegisterResponse>
              (no token issued — redirect/switch to login)
2. Login:     POST /api/auth/login    → 200 ApiResponse<AuthResponse>
              Save data.accessToken, data.expiresIn, data.user in AuthContext
3. Protected: Attach header `Authorization: Bearer <accessToken>`
4. Expiry:    No refresh/logout endpoints exist.
              On 401 Unauthorized → clear session & redirect to /auth?mode=login
```

---

## 6. CORS & Environment Variable Configuration

### Frontend (`frontend/.env.local` — never commit secrets)
```env
NEXT_PUBLIC_API_BASE_URL=https://<your-render-service>.onrender.com
```
For local development against local backend:
```env
NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
```

### Backend (Render Environment Variables)
- `CORS_ALLOWED_ORIGINS` must include:
  - Local Next.js: `http://localhost:3000`
  - Production Next.js URL: `https://<your-frontend-domain>`
  - Comma-separated, no trailing slashes.

### Alternative Proxy Option (Optional)
If CORS cannot be updated immediately on Render, add `rewrites()` in `frontend/next.config.mjs` forwarding `/api/:path*` to `${process.env.BACKEND_INTERNAL_URL}/api/:path*`. Prefer direct CORS for production clarity.

---

## 7. Recommended Folder Structure (`frontend/`)

```text
frontend/
├── app/
│   ├── auth/page.tsx
│   ├── dashboard/page.tsx
│   ├── dishes/page.tsx
│   ├── events/
│   │   ├── new/page.tsx
│   │   └── [id]/
│   │       ├── page.tsx
│   │       ├── predictions/page.tsx
│   │       └── feedback/page.tsx
│   └── history/page.tsx
├── components/
│   ├── auth-context.tsx
│   ├── auth-view.tsx
│   ├── dishes/
│   ├── events/
│   ├── predictions/
│   ├── feedback/
│   └── history/
├── lib/
│   ├── api/
│   │   ├── client.ts          # fetch wrapper, Bearer header, 401 handler, error normalization
│   │   ├── auth.ts            # register, login (unwraps ApiResponse<T>)
│   │   ├── dishes.ts
│   │   ├── events.ts
│   │   ├── predictions.ts
│   │   ├── feedback.ts
│   │   └── history.ts
│   ├── types/
│   │   └── api.ts             # TypeScript DTOs matching backend Java records/classes
│   └── utils.ts
```

---

## 8. Error Handling Strategy

- Create a normalized `ApiClientError` class (`status`, `code`, `message`, `fieldErrors`, `retryAfter`).
- **Auth endpoints (`/api/auth/**`):** Parse `ApiResponse<T>`; map `errors` (`Record<string, string>`) to form fields.
- **Core endpoints:** Parse `CoreErrorResponse`; map `details.fields` to form fields.
- **Status-specific handling:**
  - `401 Unauthorized` → clear auth state, redirect to `/auth?mode=login`.
  - `404 Not Found` → show "Resource not found" (also returned for cross-org IDs).
  - `409 FEEDBACK_REVISION_CONFLICT` → prompt user to reload latest feedback and retry.
  - `409 PREDICTION_CONTENTION` → honor `Retry-After: 2` header and offer retry.
  - `409 DEFAULT_UNIT_LOCKED` → disable `defaultUnit` field on dishes already used in events.
  - `429 Too Many Requests` → display countdown/message using `Retry-After` header (login/register/prediction default limit: 5/min).
  - Network/timeout (`AbortController`, 20s for predictions, 10s default) → show retryable banner.

---

## 9. Testing Strategy

1. **Unit / Contract Checks:** TypeScript compile (`tsc --noEmit`), API client unit tests verifying `ApiResponse<T>` unwrapping and `CoreErrorResponse` parsing.
2. **Auth Integration:** Register with valid/invalid payloads (confirm `Hotel` removed), duplicate email (`409`), login (`200` unwraps `data.data`), wrong password (`401`).
3. **Core Workflow E2E (against Render or local backend):**
   1. Register → Login
   2. Create dish → List dishes → Update/Archive dish
   3. Create event → Get/Update event → Add/Remove event dish
   4. Generate prediction (`POST`, wait up to 15s) → Get latest (`GET /latest`)
   5. Submit feedback (`expectedFeedbackRevision: 0`) → Verify `409` on stale revision
   6. Query historical records with filters & pagination
4. **Rate-limit & CORS Checks:** Verify browser preflight `OPTIONS` succeeds from `http://localhost:3000` and deployed frontend origin; verify `429` handling.

---

## 10. Implementation Phases

1. **Phase 1 — Foundation & Auth Fix:**
   - Add `NEXT_PUBLIC_API_BASE_URL` env config.
   - Create `lib/types/api.ts` and `lib/api/client.ts` + `lib/api/auth.ts`.
   - Fix `auth-view.tsx` (`data.data` unwrap, remove `'Hotel'`, wire base URL, handle Google button).
   - Fix `AuthUser` ID types (`number`) in `auth-context.tsx`.
2. **Phase 2 — Protected App Shell & Dishes:**
   - Add authenticated layout/nav and redirect guard for unauthenticated users.
   - Implement `/dishes` CRUD (create, list with `active` filter, update/archive).
3. **Phase 3 — Event Management:**
   - Implement `/events/new` and `/events/[id]` (view, edit, cancel, attach/remove Main Course dishes).
   - Store recently created event IDs client-side until a backend `GET /api/events` endpoint exists.
4. **Phase 4 — Predictions & Feedback:**
   - Implement `/events/[id]/predictions` (generate + loading state + latest view + `409`/`429` handling).
   - Implement `/events/[id]/feedback` (optimistic locking with `expectedFeedbackRevision`).
5. **Phase 5 — Historical Records & Polish:**
   - Implement `/history` with filter controls and 0-based pagination.
   - Run full E2E verification against the deployed Render backend.
