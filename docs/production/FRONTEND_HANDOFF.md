# FoodWise — Frontend Developer Handoff

Use this guide alongside:
- [API_CONTRACT.md](API_CONTRACT.md) — exact endpoints, fields, validation, and error codes.
- [ENTITY.md](ENTITY.md) — domain entities, enums, and business rules.
- [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) — high-level runtime and AI flows.

---

## 1. Prerequisites & Base URL

- Configure an environment variable for the backend base URL (local default: `http://localhost:8080`).
- **Note on CORS:** The backend does not currently configure CORS. During local development, use your frontend dev server proxy (e.g., Vite proxy) to forward `/api` to `http://localhost:8080`.

---

## 2. Authentication & Token Handling

1. `POST /api/auth/register` creates the organization and user atomically. It does **not** return a JWT.
2. `POST /api/auth/login` returns `data.accessToken` (`tokenType: "Bearer"`, `expiresIn: 3600`).
3. Send `Authorization: Bearer <accessToken>` on all protected endpoints.
4. On `401 Unauthorized`, clear the stored token and redirect to login (there is no refresh token endpoint).
5. **Never** send `organizationId` in core API requests; the backend derives it from the JWT.

---

## 3. Complete Frontend Workflow Sequence

```text
1. POST /api/auth/register                  → creates User + Organization
2. POST /api/auth/login                     → returns accessToken
3. POST /api/dishes                         → creates Main Course dishes (save dishId)
4. GET  /api/dishes?active=true             → populates menu picker
5. POST /api/events                         → creates Event (save eventId)
6. POST /api/events/{eventId}/dishes        → attaches dishes (save eventDishId)
7. POST /api/events/{eventId}/predictions   → generates Gemini prediction (save predictionId)
8. GET  /api/events/{eventId}/predictions/latest → displays latest prediction
9. PUT  /api/events/{eventId}/feedback      → submits post-event actuals (pass expectedFeedbackRevision: 0)
10. GET /api/historical-records             → displays ML-ready historical records
```

---

## 4. Key UI & Integration Rules

- **Two Response Envelopes:**
  - `/api/auth/**` wraps responses in `ApiResponse<T>` (`{ success, message, data, errors }`).
  - Core endpoints (`/api/dishes`, `/api/events`, `/api/historical-records`) return DTOs directly on success and `CoreErrorResponse` (`{ timestamp, status, code, message, details }`) on error.
- **Dish Updates (`PUT /api/dishes/{id}`):** Always include `active` (boolean) and `defaultUnit` (required).
- **Main Course Only:** Only `MAIN_COURSE` dishes are managed individually. Starters, desserts, beverages, salads, accompaniments, and other items are integer counts (`plannedOtherCategoryCounts` / `actualOtherCategoryCounts`).
- **Optimistic Locking on Feedback:** Pass `expectedFeedbackRevision` from `GET /api/events/{eventId}/feedback` (starts at `0`). On `409 FEEDBACK_REVISION_CONFLICT`, reload feedback and retry.
- **Prediction Latency:** `POST /api/events/{eventId}/predictions` calls Google Gemini synchronously (timeout `15s`). Show a loading state and handle `409 PREDICTION_CONTENTION` (respect `Retry-After: 2`).
- **Pagination:** `GET /api/historical-records` uses 0-based `page` and `size` (`1..500`, default `50`).

---

## 5. APIs Not Implemented

- No refresh token, logout, forgot-password, or profile update endpoints.
- No organization update or multi-user invite endpoints.
- No dish delete endpoint (use `PUT /api/dishes/{id}` with `active: false` to archive).
- No event list endpoint (`GET /api/events` is not implemented; track created IDs or fetch by `GET /api/events/{id}`).
- No `/actuator/health` or OpenAPI/Swagger UI endpoint.

---

## 6. Integration Checklist

- [ ] Base URL configured via env var and proxied for CORS.
- [ ] Auth wrapper handles `ApiResponse<T>` vs `CoreErrorResponse`.
- [ ] Bearer token attached to all core requests; `401` redirects to login.
- [ ] Enum dropdowns match [ENTITY.md](ENTITY.md) Section C exactly.
- [ ] Prediction button disables during in-flight request (15s timeout).
- [ ] Feedback form tracks `expectedFeedbackRevision` and handles `409` conflicts.
