# FoodWise Backend — System Architecture

## 1. System Overview

FoodWise is implemented as a **single modular Spring Boot monolith** (`com.foodwise.backend`) backed by **TiDB Cloud Starter** (PostgreSQL-compatible) and **Google Gemini** (invoked via Spring AI's native `ChatClient`). There are no microservices, message queues, or separate ML inference services deployed yet.

---

## 2. Package & Component Architecture

```text
backend/src/main/java/com/foodwise/backend/
├── ai/          AiConfig, GeminiPromptBuilder, GeminiPredictionPayload, GeminiResponseValidator
├── common/
│   ├── db/      PgErrorClassifier, TransactionLockHelper
│   ├── tenant/  AuthenticatedTenant, TenantContextService
│   ├── time/    ClockConfig
│   └── util/    UnitConversionUtil
├── config/      SecurityConfig, JwtAuthenticationFilter, RateLimitFilter
├── controller/  AuthController
├── dish/        Dish, DishCategory, FoodType, CanonicalUnit, DishController, DishService, DishRepository, dto/
├── dto/         request/ (RegisterRequest, LoginRequest), response/ (ApiResponse, AuthResponse, RegisterResponse)
├── entity/      Organization, OrganizationType, User
├── event/       Event, EventDish, EventStatus, EventType, MealType, ServingStyle, DishServingStatus,
│                EventController, EventService, EventRepository, EventDishRepository, MenuSnapshotBuilder, dto/
├── exception/   CoreApiException, CoreErrorCodes, CoreErrorResponse, DuplicateEmailException,
│                GlobalExceptionHandler, InvalidCredentialsException, UnauthorizedTenantException
├── feedback/    FeedbackController, FeedbackService, dto/
├── history/     HistoricalConsumptionRecord, FeatureSource, HistoricalRecordController,
│                HistoricalRecordSyncService, HistoricalRetrievalService, DerivedMetricsCalculator,
│                MlEligibilityEvaluator, HistoricalConsumptionRecordRepository, dto/
├── prediction/  Prediction, PredictionItem, PredictionStatus, PredictionBasis, ConfidenceLevel,
│                PredictionController, PredictionFacade, PredictionInputAssembler, PredictionWriter,
│                PredictionRetryPolicy, PredictionRepository, PredictionItemRepository, dto/
├── repository/  OrganizationRepository, UserRepository
├── service/     AuthService, JwtService
└── validation/  IsoCountryCode, NormalizedEmail, TrimmedSize, Utf8ByteLength (+ validators)
```

---

## 3. High-Level Architecture Diagram

```mermaid
flowchart LR
    Client["Next.js 16 Frontend (Cloudflare Workers)"]
    Sec["SecurityConfig + JwtAuthenticationFilter + RateLimitFilter"]
    Ctrl["REST Controllers (6)"]
    Svc["Services / Facade"]
    Repo["Spring Data JPA Repositories (8)"]
    DB[("TiDB Cloud Starter (PG-compatible)")]
    AI["Spring AI ChatClient (Google Gemini)"]

    Client -->|"HTTPS / JSON + Bearer JWT"| Sec
    Sec --> Ctrl
    Ctrl --> Svc
    Svc --> Repo
    Repo -->|"PostgreSQL JDBC"| DB
    Svc -->|"Prompt + JSON schema"| AI
```

---

## 4. Key Runtime Flows

### 4.1 Authentication & Tenant Derivation

1. Clients register via `POST /api/auth/register` (atomically creates `Organization` + `User` with BCrypt password hash).
2. Clients authenticate via `POST /api/auth/login` and receive a signed HS256 JWT containing only `sub` (user ID), `iat`, and `exp`.
3. For protected endpoints, `JwtAuthenticationFilter` validates the JWT signature/expiration, verifies `userRepository.existsById(userId)`, and sets `userId` as the `SecurityContext` principal.
4. `TenantContextService.requireCurrentTenant()` looks up the user's `organizationId` via `UserRepository.findOrganizationIdById(userId)` — clients never supply `organizationId` in core API requests.

### 4.2 Organization-Scoped Data Flow

- Every core table (`dishes`, `events`, `event_dishes`, `predictions`, `prediction_items`, `historical_consumption_records`) carries `organization_id` and composite foreign keys enforcing same-organization references at the database layer.
- All repositories scope queries by `organizationId`. Accessing another organization's resource ID returns `404 Not Found` (`RESOURCE_NOT_FOUND`).

### 4.3 Prediction Workflow (Spring AI + Gemini)

```mermaid
sequenceDiagram
    participant C as Client
    participant PC as PredictionController
    participant PF as PredictionFacade
    participant IA as PredictionInputAssembler
    participant HR as HistoricalRetrievalService
    participant AI as ChatClient (Gemini)
    participant GV as GeminiResponseValidator
    participant PW as PredictionWriter
    participant DB as TiDB

    C->>PC: POST /api/events/{eventId}/predictions
    PC->>PF: generatePrediction(eventId)
    PF->>IA: assemble event + menu snapshot
    IA->>HR: retrieve top-K (default 7) eligible history
    HR->>DB: query historical_consumption_records
    PF->>AI: prompt (JSON response MIME type, temp 0.2)
    AI-->>PF: JSON prediction payload
    PF->>GV: validate dish coverage, units, non-negative values
    PF->>PW: persist versioned Prediction + PredictionItems
    PW->>DB: retire previous is_latest, insert new version, set event status PREDICTED
    PF-->>C: 201 Created (PredictionResponse)
```

- `PredictionInputAssembler` and `HistoricalRetrievalService` pull up to `app.history.top-k` (default `7`) historical records for the organization's dishes.
- `PredictionBasis` is classified as `COLD_START`, `PARTIAL_HISTORY`, or `HISTORY_BASED`.
- `AiConfig` exposes Spring AI's native `ChatClient` bean. `application.properties` configures `gemini-3.5-flash-lite`, `temperature=0.2`, `response-mime-type=application/json`, and `app.ai.timeout-ms=15000`.
- `PredictionWriter` writes predictions transactionally using `TransactionLockHelper`, retires any previous `is_latest = true` row, and handles concurrent write conflicts via `PredictionRetryPolicy` and `PgErrorClassifier`.

### 4.4 Feedback-to-History Flow

1. Client submits `PUT /api/events/{eventId}/feedback` with `expectedFeedbackRevision` (optimistic concurrency control).
2. `FeedbackService` locks the event row, validates state, serving statuses, quantities, and prediction lineage (`feedback_prediction_id` locked once `feedback_revision > 0`, enforced by DB trigger `trg_events_lineage_lock`).
3. `FeedbackService` updates `events` and `event_dishes` and invokes `HistoricalRecordSyncService`.
4. `DerivedMetricsCalculator` computes `signed_prediction_error`, `absolute_error`, `absolute_percentage_error`, `actual_consumed_per_guest`, `waste_ratio`, and `unaccounted_quantity`.
5. `MlEligibilityEvaluator` sets `is_ml_eligible` and `data_quality_flags_json`.
6. One row per `(event_id, dish_id)` is upserted in `historical_consumption_records`.

---

## 5. External Dependencies

| Dependency | Purpose | Configuration |
|---|---|---|
| TiDB Cloud Starter (PG-compatible) | Primary relational database | `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` |
| Google Gemini API | Demand prediction generation | `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_TIMEOUT_MS` |
| Cloudflare Workers (OpenNext) | Frontend hosting & runtime | `frontend/wrangler.jsonc`, `frontend/open-next.config.ts`, `NEXT_PUBLIC_API_BASE_URL` |
