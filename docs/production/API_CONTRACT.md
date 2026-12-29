# FoodWise Backend — REST API Contract

**Authoritative Sources:** All 6 Spring `@RestController` classes and their request/response DTOs in `backend/src/main/java/com/foodwise/backend/`.  
**OpenAPI / Swagger:** Not currently generated (`springdoc-openapi` is not in `backend/pom.xml`).  
**Total Implemented Endpoints:** 17 business endpoints + 2 public Actuator endpoints (`/actuator/health`, `/actuator/info`)

---

## 1. Authentication & Response Envelopes

- **Public endpoints:** `POST /api/auth/register`, `POST /api/auth/login`
- **Protected endpoints:** All other `/api/**` endpoints require:
  ```http
  Authorization: Bearer <accessToken>
  ```
- **Tenant derivation:** The backend extracts `userId` from the JWT `sub` claim and resolves `organizationId` from the `users` table. Never send `organizationId` in core API requests.
- **Auth envelope (`/api/auth/**`):** Returns `ApiResponse<T>`:
  ```json
  { "success": true, "message": "...", "data": { ... }, "errors": null }
  ```
- **Core endpoints (`/api/dishes`, `/api/events`, `/api/historical-records`):** Return the DTO directly on success and `CoreErrorResponse` on error:
  ```json
  {
    "timestamp": "2026-12-29T01:00:00Z",
    "status": 400,
    "code": "VALIDATION_FAILED",
    "message": "Validation failed",
    "details": { "fields": { "name": "Dish name is required" } }
  }
  ```

### Standard Core Error Codes (`CoreErrorCodes`)

`VALIDATION_FAILED` (`400`), `UNIT_MISMATCH` (`400`), `PREDICTION_ID_REQUIRED` (`400`), `PREDICTION_ID_NOT_ALLOWED` (`400`), `INVALID_SERVING_STATE` (`400`), `DISH_ARCHIVED` (`400`), `RESOURCE_NOT_FOUND` (`404`), `DUPLICATE_RESOURCE` (`409`), `INVALID_EVENT_STATE` (`409`), `LINEAGE_LOCKED` (`409`), `FEEDBACK_REVISION_CONFLICT` (`409`), `INPUT_CHANGED` (`409`), `DEFAULT_UNIT_LOCKED` (`409`), `PREDICTION_CONTENTION` (`409`, includes `Retry-After: 2`), `PREDICTION_WRITE_CONFLICT` (`409`), `AI_PROVIDER_FAILED`, `AI_RESPONSE_INVALID`, `INTERNAL_ERROR` (`500`).

---

## 2. Authentication Module (`AuthController`)

### 2.1 Register User & Organization
- **Method / Path:** `POST /api/auth/register` (Public, `201 Created`)
- **Request (`RegisterRequest`):**
  - `fullName` (`string`, required, 2–100 trimmed chars)
  - `email` (`string`, required, valid email, trimmed + lowercased)
  - `password` (`string`, required, 8–72 UTF-8 bytes, never trimmed)
  - `organization` (`object`, required): `organizationName` (2–150), `organizationType` (`OrganizationType`), `addressLine` (3–200), `city` (2–100), `state` (optional, max 100), `postalCode` (optional, max 20), `country` (ISO 3166-1 alpha-2, uppercased)
- **Response (`ApiResponse<RegisterResponse>`):** `id`, `fullName`, `email`, `organization{id, organizationName, organizationType, addressLine, city, state, postalCode, country}`, `createdAt`.
- **Errors:** `400` (validation), `409` (duplicate email).
- **Side Effect:** Atomically creates 1 `organizations` row and 1 `users` row. Does **not** return a JWT.

### 2.2 Login
- **Method / Path:** `POST /api/auth/login` (Public, `200 OK`)
- **Request (`LoginRequest`):** `email` (required), `password` (required, 1–72 UTF-8 bytes)
- **Response (`ApiResponse<AuthResponse>`):**
  ```json
  {
    "success": true,
    "message": "Login successful",
    "data": {
      "accessToken": "[REDACTED]",
      "tokenType": "Bearer",
      "expiresIn": 3600,
      "user": {
        "id": 2,
        "fullName": "Jane Doe",
        "email": "user@example.com",
        "organizationId": 2,
        "organizationName": "Example Catering Services"
      }
    },
    "errors": null
  }
  ```
- **Errors:** `400` (validation), `401` (invalid credentials).

---

## 3. Dish Management Module (`DishController`)

All endpoints require Bearer JWT and are organization-scoped.

| Method | Path | Success | Purpose |
|---|---|---|---|
| `POST` | `/api/dishes` | `201 Created` | Create a Main Course dish |
| `GET` | `/api/dishes?active={bool}` | `200 OK` | List org dishes (optional `active` filter) |
| `PUT` | `/api/dishes/{id}` | `200 OK` | Update dish details or `active` flag |

- **`CreateDishRequest`:** `name` (req, 1–120), `category` (opt, must be `MAIN_COURSE`), `foodType` (req, `FoodType`), `tasteTags` (opt, max 20 strings ≤32 chars), `defaultUnit` (req, `CanonicalUnit`), `standardPortionQty` (opt, ≥0), `description` (opt, ≤500).
- **`UpdateDishRequest`:** Same fields as `CreateDishRequest` plus `active` (`boolean`, **required**). Note: `defaultUnit` cannot be changed once referenced by an event (`409 DEFAULT_UNIT_LOCKED`).
- **`DishResponse`:** `id`, `name`, `category`, `foodType`, `tasteTags`, `defaultUnit`, `standardPortionQty`, `description`, `active`.

---

## 4. Event Management Module (`EventController`)

All endpoints require Bearer JWT and are organization-scoped.

| Method | Path | Success | Purpose |
|---|---|---|---|
| `GET` | `/api/events?page=0&size=20` | `200 OK` | List org events (paginated, sorted `eventDate DESC, id DESC`) |
| `POST` | `/api/events` | `201 Created` | Create event (`PLANNED`) |
| `GET` | `/api/events/{id}` | `200 OK` | Get event detail + dishes + counts |
| `PUT` | `/api/events/{id}` | `200 OK` | Update event |
| `POST` | `/api/events/{id}/cancel` | `200 OK` | Cancel event (`CANCELLED`) |
| `POST` | `/api/events/{id}/dishes` | `201 Created` | Attach Main Course dishes |
| `DELETE` | `/api/events/{id}/dishes/{eventDishId}` | `200 OK` | Remove dish from event |

- **Pagination (`GET /api/events`):**
  - Query parameters: `page` (`int`, default `0`, must be `>= 0`), `size` (`int`, default `20`, must be `1..500`). Invalid values return `400 VALIDATION_FAILED`.
  - Sorting: fixed default `eventDate DESC, id DESC`.
  - Tenant isolation: resolves `organizationId` exclusively via `TenantContextService` from the authenticated JWT.
  - Response (`EventPageResponse`, unwrapped):
    ```json
    {
      "page": 0,
      "size": 20,
      "totalElements": 3,
      "totalPages": 1,
      "content": [
        {
          "id": 12,
          "name": "Annual Gala",
          "eventDate": "2026-12-30",
          "expectedGuestCount": 250,
          "status": "PLANNED"
        }
      ]
    }
    ```
  - Item DTO (`EventSummaryResponse`): `id`, `name`, `eventDate`, `expectedGuestCount`, `status`.

- **`EventUpsertRequest`:** `name` (req, 1–160), `eventDate` (`YYYY-MM-DD`, req), `eventType` (req), `mealType` (req), `servingStyle` (req), `isFestivalOrHoliday` (bool, req), `expectedGuestCount` (int ≥1, req), `notes` (opt, ≤1000), `plannedOtherCategoryCounts` (`OtherCategoryCountsDto`, req: `starterCount`, `dessertCount`, `beverageCount`, `saladCount`, `accompanimentCount`, `otherCount` — all int ≥0).
- **`AddEventDishesRequest`:** `dishes` (non-empty list of `{ dishId (req), plannedPortionQty (opt ≥0), notes (opt ≤500), unplanned (opt), unit (opt) }`).
- **`AddEventDishesResponse`:** `{ eventId, added: [{ eventDishId, dishId, unit, servingStatus, unplanned, addedAfterPrediction }] }`.
- **`RemoveEventDishResponse`:** `{ eventId, eventDishId, outcome }`.
- **`EventDetailResponse`:** `id`, `name`, `eventDate`, `eventType`, `mealType`, `servingStyle`, `isFestivalOrHoliday`, `expectedGuestCount`, `actualGuestCount`, `status`, `notes`, `mainCourseDishes[]`, `plannedOtherCategoryCounts`, `actualOtherCategoryCounts`, `feedbackRevision`, `feedbackPredictionId`.

---

## 5. Prediction Module (`PredictionController`)

All endpoints require Bearer JWT and are organization-scoped.

| Method | Path | Success | Purpose |
|---|---|---|---|
| `POST` | `/api/events/{eventId}/predictions` | `201 Created` | Generate a new versioned Gemini prediction |
| `GET` | `/api/events/{eventId}/predictions/latest` | `200 OK` | Retrieve the latest `SUCCESS` prediction |

- **`PredictionResponse`:** `id`, `eventId`, `version`, `isLatest`, `status`, `stale`, `predictionBasis`, `historicalRecordsUsed`, `expectedGuestCount`, `overallConfidence`, `modelName`, `promptVersion`, `generatedAt`, `items[{ predictionItemId, eventDishId, dishId, estimatedConsumption, unit, confidence, reasoning, assumptions[] }]`.
- **Side Effect:** Calls Google Gemini via Spring AI `ChatClient`, persists `predictions` + `prediction_items`, sets previous `is_latest` to `false`, and updates event `status` to `PREDICTED`.

---

## 6. Feedback Module (`FeedbackController`)

All endpoints require Bearer JWT and are organization-scoped.

| Method | Path | Success | Purpose |
|---|---|---|---|
| `GET` | `/api/events/{eventId}/feedback` | `200 OK` | Retrieve current feedback & revision history |
| `PUT` | `/api/events/{eventId}/feedback` | `200 OK` | Submit or revise event feedback (patch semantics) |

- **`FeedbackPatchRequest`:** Uses explicit presence tracking (omitted fields stay unchanged; explicit `null` clears them).
  - `expectedFeedbackRevision` (`integer >= 0`, **required** — optimistic lock; starts at `0` for new events)
  - `predictionId` (`Long`, optional; locked after first submission)
  - `actualGuestCount` (`integer >= 0`, optional)
  - `actualOtherCategoryCounts` (`OtherCategoryCountsDto`, optional)
  - `feedbackNotes` (`string <= 1000`, optional)
  - `dishOutcomes` (list of `{ eventDishId (req), servingStatus, unit, preparedQuantity, actualConsumedQuantity, leftoverQuantity, outcomeNotes }`)
- **`FeedbackResponse`:** `eventId`, `status`, `feedbackRevision`, `feedbackPredictionId`, `actualGuestCount`, `actualOtherCategoryCounts`, `feedbackSubmittedAt`, `feedbackNotes`, `dishOutcomes[]`, `revisionHistory[]`.
- **Side Effect:** Increments `feedbackRevision`, locks `feedbackPredictionId`, computes derived metrics, and upserts rows into `historical_consumption_records`.

---

## 7. Historical Records Module (`HistoricalRecordController`)

| Method | Path | Success | Purpose |
|---|---|---|---|
| `GET` | `/api/historical-records` | `200 OK` | Paginated search over org's historical records |

- **Query parameters:**
  - `mlEligibleOnly` (`boolean`, default `false`)
  - `requirePredictionLineage` (`boolean`, default `false`)
  - `dishId` (`Long`, optional)
  - `fromDate` (`YYYY-MM-DD`, optional)
  - `toDate` (`YYYY-MM-DD`, optional; must not be before `fromDate`)
  - `page` (`int`, default `0`, must be `>= 0`)
  - `size` (`int`, default `50`, must be `1..500`)
- **`HistoricalRecordPageResponse`:** `{ page, size, totalElements, content: HistoricalRecordDto[] }`.
