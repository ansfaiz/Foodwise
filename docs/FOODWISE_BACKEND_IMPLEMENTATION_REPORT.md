# FoodWise — Backend Implementation Report

## A. Project Overview
- **Project Name:** FoodWise Backend (`com.foodwise:backend`)
- **Architecture Version:** v1.3.2 (`docs/FOODWISE_CORE_MODULE_ARCHITECTURE_v1.3.2.md`)
- **Technology Stack:** Java 21, Spring Boot `4.2.1`, Spring Data JPA / Hibernate `7.4.18.Final`, Spring Security + JWT (`jjwt 0.12.7`), Maven
- **Database Platform:** TiDB Cloud Starter (PostgreSQL-compatible)
- **Current Implementation Stage:** Phase 5 — Testing and Hardening (COMPLETED)

## B. Overall Implementation Progress
- **Total Phases:** 6 (Phase 0 – Phase 5)
- **Completed Phases:** 6 (Phase 0, Phase 1, Phase 2, Phase 3, Phase 4, Phase 5)
- **In-Progress Phase:** None (All phases complete)
- **Blocked Tasks:** 0
- **Overall Progress:** 37 / 37 tasks (100.0%)

---

## C. Phase-wise Implementation Report

### Phase 0 — Foundation and Existing Backend Integration (`COMPLETED`)

**1. Objectives**
- Configure PostgreSQL/TiDB driver for `PSQLException` inspection without adding Flyway or Liquibase.
- Switch Hibernate `ddl-auto` default to `validate` and add Gemini / timezone / history configuration properties.
- Set up versioned SQL DDL (`v1.3.2_core_module.sql`) and non-destructively verify/apply it to `foodwise`.
- Implement `ClockConfig`, `TenantContextService`, `TransactionLockHelper`, `PgErrorClassifier`, and v1.3.2 §13.6 error handling while keeping existing auth working.

**2. Actual implementation**
- Set `org.postgresql:postgresql` to `compile` scope in `backend/pom.xml`.
- Updated `backend/src/main/resources/application.properties` with `spring.jpa.hibernate.ddl-auto=${SPRING_JPA_DDL_AUTO:validate}`, `app.timezone`, `app.history.top-k`, and `app.gemini.*`.
- Created `v1.3.2_core_module.sql` and applied all 19 DDL statements to `foodwise` after verifying `organizations` (1 row) and `users` (1 row) and confirming zero existing core tables.
- Implemented `ClockConfig`, `UserRepository.findOrganizationIdById`, `AuthenticatedTenant`, `TenantContextService`, `TransactionLockHelper`, `PgErrorClassifier`, `CoreErrorResponse`, `CoreErrorCodes`, `CoreApiException`, `UnauthorizedTenantException`, and updated `GlobalExceptionHandler` to preserve `/api/auth/**` `ApiResponse` while serving `CoreErrorResponse` on core endpoints.

**3. Files created**
- `backend/src/main/resources/db/schema/v1.3.2_core_module.sql`
- `backend/src/main/java/com/foodwise/backend/common/time/ClockConfig.java`
- `backend/src/main/java/com/foodwise/backend/common/tenant/AuthenticatedTenant.java`
- `backend/src/main/java/com/foodwise/backend/common/tenant/TenantContextService.java`
- `backend/src/main/java/com/foodwise/backend/common/db/TransactionLockHelper.java`
- `backend/src/main/java/com/foodwise/backend/common/db/PgErrorClassifier.java`
- `backend/src/main/java/com/foodwise/backend/exception/CoreErrorResponse.java`
- `backend/src/main/java/com/foodwise/backend/exception/CoreErrorCodes.java`
- `backend/src/main/java/com/foodwise/backend/exception/CoreApiException.java`
- `backend/src/main/java/com/foodwise/backend/exception/UnauthorizedTenantException.java`
- `backend/src/test/java/com/foodwise/backend/common/db/PgErrorClassifierTest.java`
- `docs/FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md`

**4. Files modified**
- `backend/pom.xml` — Removed `<scope>runtime</scope>` from `org.postgresql:postgresql`.
- `backend/src/main/resources/application.properties` — Switched default `ddl-auto` to `validate`; added `app.timezone`, `app.history.top-k`, `app.gemini.*`.
- `backend/src/main/java/com/foodwise/backend/repository/UserRepository.java` — Added `findOrganizationIdById(Long userId)`.
- `backend/src/main/java/com/foodwise/backend/exception/GlobalExceptionHandler.java` — Added `CoreApiException`, lock contention, `DataIntegrityViolationException` (`PgErrorClassifier`), and `CoreErrorResponse` handling for non-auth paths.
- `docs/FOODWISE_BACKEND_IMPLEMENTATION_PLAN.md` — Added Phase Progress Summary table and Phase 0–5 task checklists.

**5. Database changes**
- Applied `backend/src/main/resources/db/schema/v1.3.2_core_module.sql` (19/19 statements succeeded) to `foodwise` (`public` schema).
- Created tables: `dishes`, `events`, `event_dishes`, `predictions`, `prediction_items`, `historical_consumption_records`, indexes, circular FK `fk_events_feedback_prediction`, function `enforce_event_lineage_lock()`, and trigger `trg_events_lineage_lock`.
- Preserved `organizations` (1 row) and `users` (1 row) untouched.

**6. API implementation**
- Existing `/api/auth/register` and `/api/auth/login` preserved; core error envelope (`CoreErrorResponse`) wired for core endpoints.

**7. Testing and verification**
- `./mvnw test` in `backend/`: 20 tests run, 0 failures, 0 errors, 0 skipped (`BackendApplicationTests`: 1, `AuthIntegrationTest`: 12, `JwtServiceTest`: 3, `PgErrorClassifierTest`: 4).

**8. Pending work**
- None for Phase 0.

**9. Phase acceptance**
- **Status:** PASS — All 6 tasks completed and verified.

---

### Phase 1 — Core Entities and Repositories (`COMPLETED`)

**1. Objectives**
- Implement the 12 core domain enums, 6 core JPA entities, and 6 organization-scoped repositories matching v1.3.2 DDL.
- Verify Hibernate `ddl-auto=validate` against live TiDB Cloud Starter `foodwise` database and repository behavior in tests.

**2. Actual implementation**
- Created 12 domain enums across `dish`, `event`, `prediction`, and `history` packages.
- Implemented `Dish`, `Event`, `EventDish`, `Prediction`, `PredictionItem`, and `HistoricalConsumptionRecord` using scalar `Long` FK mappings, `@JdbcTypeCode(SqlTypes.JSON)` for JSONB columns, `@CreationTimestamp`/`@UpdateTimestamp` on `Instant` fields, and exact `DECIMAL` scales.
- Implemented `DishRepository`, `EventRepository` (`lockByIdAndOrg` with `PESSIMISTIC_WRITE`), `EventDishRepository`, `PredictionRepository` (`retireLatest` bulk update setting `updatedAt`), `PredictionItemRepository`, and `HistoricalConsumptionRecordRepository`.

**3. Files created**
- Enums: `DishCategory`, `FoodType`, `CanonicalUnit`, `EventStatus`, `EventType`, `MealType`, `ServingStyle`, `DishServingStatus`, `PredictionStatus`, `PredictionBasis`, `ConfidenceLevel`, `FeatureSource`.
- Entities: `Dish`, `Event`, `EventDish`, `Prediction`, `PredictionItem`, `HistoricalConsumptionRecord`.
- Repositories: `DishRepository`, `EventRepository`, `EventDishRepository`, `PredictionRepository`, `PredictionItemRepository`, `HistoricalConsumptionRecordRepository`.
- Tests: `backend/src/test/java/com/foodwise/backend/CoreEntityRepositoryTest.java`.

**4. Files modified**
- None.

**5. Database changes**
- Verified live Hibernate `ddl-auto=validate` against `foodwise` TiDB Cloud Starter (`BackendApplication` started in 10.951s with 8 entities and 8 repositories).

**6. API implementation**
- None in Phase 1.

**7. Testing and verification**
- `./mvnw test` (H2): 21 tests run, 0 failures, 0 errors, 0 skipped (includes `CoreEntityRepositoryTest`).
- Live TiDB `ddl-auto=validate`: `BackendApplication` started cleanly with zero schema validation errors.

**8. Pending work**
- None for Phase 1.

**9. Phase acceptance**
- **Status:** PASS — All 8 tasks completed and verified.

---

### Phase 2 — Core Business Logic (`COMPLETED`)

**1. Objectives**
- Implement Dish catalog CRUD, Event lifecycle, `planned_menu_snapshot_json`, category-wise counts, and `EventDish` add/remove rules with tenant isolation and `FOR UPDATE` locking.

**2. Actual implementation**
- Implemented `UnitConversionUtil` (KG/G, L/ML, PIECE conversion with `UNIT_MISMATCH`) and `MenuSnapshotBuilder` (deterministic `mainCourseDishes` + `otherCategoryCounts`).
- Implemented `DishService` and `DishController` (`POST /api/dishes`, `GET /api/dishes?active=...`, `PUT /api/dishes/{id}`) with normalized-name uniqueness and `DEFAULT_UNIT_LOCKED`.
- Implemented `EventService` and `EventController` (`POST /api/events`, `GET /api/events/{id}`, `PUT /api/events/{id}`, `POST /api/events/{id}/cancel`, `POST /api/events/{id}/dishes`, `DELETE /api/events/{id}/dishes/{eventDishId}`) with snapshot idempotency, `DISH_ARCHIVED` rejection, and `DELETED` vs `MARKED_REMOVED` handling.

**3. Files created**
- `common/util/UnitConversionUtil.java`
- `dish/dto/{CreateDishRequest,UpdateDishRequest,DishResponse}.java`, `dish/{DishService,DishController}.java`
- `event/MenuSnapshotBuilder.java`, `event/dto/{OtherCategoryCountsDto,EventUpsertRequest,EventDetailResponse,AddEventDishesRequest,AddEventDishesResponse,RemoveEventDishResponse}.java`, `event/{EventService,EventController}.java`
- Tests: `UnitConversionUtilTest.java`, `DishAndEventIntegrationTest.java`

**4. Files modified**
- `common/db/TransactionLockHelper.java` — Added PostgreSQL detection so `SET LOCAL lock_timeout = '3s'` executes on PostgreSQL/TiDB and skips cleanly on H2 tests.

**5. Database changes**
- None.

**6. API implementation**
- `POST /api/dishes`, `GET /api/dishes`, `PUT /api/dishes/{id}`
- `POST /api/events`, `GET /api/events/{id}`, `PUT /api/events/{id}`, `POST /api/events/{id}/cancel`
- `POST /api/events/{id}/dishes`, `DELETE /api/events/{id}/dishes/{eventDishId}`

**7. Testing and verification**
- `UnitConversionUtilTest` (2 tests) and `DishAndEventIntegrationTest` (2 tests) passed.

**8. Pending work**
- None for Phase 2.

**9. Phase acceptance**
- **Status:** PASS — All 6 tasks completed and verified.

---

### Phase 3 — Gemini Prediction Integration (`COMPLETED`)

**1. Objectives**
- Implement SQL-first org-scoped historical retrieval, Gemini API integration, structured response validation, and locked prediction persistence with version-conflict retry.

**2. Actual implementation**
- Implemented `HistoricalRetrievalService` (SQL-first, org-scoped, `event_date < targetEventDate`, `event_id <> targetEventId`, excluding `REMOVED`/unserved leakage, independent of ML eligibility).
- Implemented `GeminiProperties`, `GeminiPromptBuilder`, `GeminiClient` (`RestClient`), and `GeminiResponseValidator`.
- Implemented `PredictionInputAssembler`, `PredictionWriter` (`REQUIRES_NEW`, `READ_COMMITTED`, `retireLatest`, `FAILED` persistence), `PredictionRetryPolicy` (retries only `SQLSTATE 23505` on `uq_predictions_event_version`), `PredictionFacade`, and `PredictionController`.

**3. Files created**
- `history/HistoricalRetrievalService.java`
- `ai/{GeminiProperties,GeminiPredictionPayload,GeminiPromptBuilder,GeminiClient,GeminiResponseValidator}.java`
- `prediction/dto/PredictionResponse.java`, `prediction/{PredictionInputAssembler,PredictionWriter,PredictionRetryPolicy,PredictionFacade,PredictionController}.java`
- Tests: `PredictionIntegrationTest.java`

**4. Files modified**
- None.

**5. Database changes**
- None.

**6. API implementation**
- `POST /api/events/{id}/predictions`, `GET /api/events/{id}/predictions/latest`

**7. Testing and verification**
- Full `./mvnw test`: 26 tests run, 0 failures, 0 errors, 0 skipped (including `PredictionIntegrationTest` covering `COLD_START`, `AI_PROVIDER_FAILED` persistence, post-prediction `addedAfterPrediction`, stale flag, and `MARKED_REMOVED`).

**8. Pending work**
- None for Phase 3.

**9. Phase acceptance**
- **Status:** PASS — All 6 tasks completed and verified.

---

### Phase 4 — Feedback and Historical Records (`COMPLETED`)

**1. Objectives**
- Implement partial/complete feedback patches, revision history, immutable lineage locking, derived metrics, HCR upsert, ML eligibility evaluation, and filtered HCR query API.

**2. Actual implementation**
- Implemented `DerivedMetricsCalculator` (guest variance, signed/abs/percentage error, per-guest consumption, waste ratio, unaccounted quantity, `MASS_BALANCE_MISMATCH`) and `MlEligibilityEvaluator`.
- Implemented `HistoricalRecordSyncService` (upserts `(event_id, dish_id)` HCR rows, sets `feature_source`, `features_verified_pre_event`, lineage consistency, and ML eligibility).
- Implemented `FeedbackService` and `FeedbackController` (`GET /api/events/{id}/feedback`, `PUT /api/events/{id}/feedback`) with `FeedbackPatchRequest` presence tracking, `expectedFeedbackRevision` conflict detection, `LINEAGE_LOCKED` enforcement, `saveAndFlush` before HCR sync, and completion transition.
- Implemented `HistoricalRecordController` (`GET /api/historical-records`) with filtering and pagination (`size <= 500`).

**3. Files created**
- `history/{DerivedMetricsCalculator,MlEligibilityEvaluator,HistoricalRecordSyncService,HistoricalRecordController}.java`, `history/dto/{HistoricalRecordDto,HistoricalRecordPageResponse}.java`
- `feedback/dto/{FeedbackPatchRequest,FeedbackResponse}.java`, `feedback/{FeedbackService,FeedbackController}.java`
- Tests: `DerivedMetricsCalculatorTest.java`, `PredictionRetryPolicyTest.java`, `FeedbackAndHistoryIntegrationTest.java`

**4. Files modified**
- `prediction/PredictionRepository.java` — Added `existsByEventIdAndOrganizationIdAndStatus`.

**5. Database changes**
- None.

**6. API implementation**
- `GET /api/events/{id}/feedback`, `PUT /api/events/{id}/feedback`, `GET /api/historical-records`

**7. Testing and verification**
- `DerivedMetricsCalculatorTest` (2), `PredictionRetryPolicyTest` (3), `FeedbackAndHistoryIntegrationTest` (2) passed in `./mvnw test` (33/33 total).

**8. Pending work**
- None for Phase 4.

**9. Phase acceptance**
- **Status:** PASS — All 6 tasks completed and verified.

---

### Phase 5 — Testing and Hardening (`COMPLETED`)

**1. Objectives**
- Verify full unit/integration test suite, tenant isolation, TiDB PostgreSQL-compatible constraints/triggers/concurrency, Gemini failure handling, and documentation synchronization.

**2. Actual implementation**
- Executed full `./mvnw test` suite (33 tests across unit, JPA repository, auth regression, and MockMvc integration suites).
- Executed isolated TiDB Cloud Starter verification (`foodwise_phase5_test`, dropped after test) confirming `trg_events_lineage_lock` (`SQLSTATE 23514`), `SELECT ... FOR UPDATE` + `SET LOCAL lock_timeout` (`SQLSTATE 55P03`), and `uq_predictions_event_version` (`SQLSTATE 23505`).

**3. Files created**
- None (verification scripts run in scratch and cleaned up).

**4. Files modified**
- `docs/FOODWISE_BACKEND_IMPLEMENTATION_PLAN.md` & `docs/FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md` — Synchronized final status (37/37 tasks).

**5. Database changes**
- Verified isolated `foodwise_phase5_test` and dropped cleanly; production `foodwise` database remains intact with all 6 core tables + preserved `organizations` and `users`.

**6. API implementation**
- All v1.3.2 REST endpoints verified.

**7. Testing and verification**
- `./mvnw test`: 33 tests run, 0 failures, 0 errors, 0 skipped.
- TiDB `foodwise` `ddl-auto=validate`: PASS.
- TiDB `foodwise_phase5_test` trigger/lock/unique concurrency checks: PASS.

**8. Pending work**
- None.

**9. Phase acceptance**
- **Status:** PASS — All 5 tasks completed and verified.

---

## D. Important Technical Decisions
- **Error Envelope Coexistence:** Existing `/api/auth/**` endpoints use `ApiResponse<T>` (`AUTHENTICATION_API_CONTRACT.md`). Core module endpoints (`/api/dishes`, `/api/events`, `/api/historical-records`, etc.) use v1.3.2 §13.6 `CoreErrorResponse` (`timestamp`, `status`, `code`, `message`, `details`).
- **SQL-Based Schema Management:** No Flyway or Liquibase; `v1.3.2_core_module.sql` is the authoritative DDL source with `spring.jpa.hibernate.ddl-auto=validate`.

## E. Issues and Resolutions
- None recorded yet.

## F. Current Project State
- **Working functionality:** All Phase 0–5 core backend endpoints (`/api/dishes`, `/api/events`, `/api/events/{id}/dishes`, `/api/events/{id}/predictions`, `/api/events/{id}/feedback`, `/api/historical-records`) and existing `/api/auth/**` endpoints.
- **Incomplete functionality:** None.
- **Known limitations:** Live Gemini API calls require `GEMINI_API_KEY` environment variable at runtime (mocked in automated tests).
- **Configuration still required:** Set `GEMINI_API_KEY` in deployment environment.
- **Next exact implementation task:** None — all 37 / 37 tasks completed.

## G. Final Verification
- `./mvnw test` (offline regression suite): 33 / 33 tests passing (`LiveGeminiVerificationTest` skipped when `GEMINI_API_KEY` is unset).
- `./mvnw test -Dtest=LiveGeminiVerificationTest` (with `GEMINI_API_KEY` from `backend/.env` against H2): 2 / 2 live Gemini API tests passing.
- TiDB `foodwise` `ddl-auto=validate`: PASS.
- TiDB `foodwise_phase5_test` trigger/lock/unique verification: PASS.
- Overall implementation status: **COMPLETED**.

---

## H. Live Gemini API Verification Baseline (Pre-Spring AI Migration)

**Verification Date:** 2026-12-29  
**Configured Model:** `gemini-3.5-flash-lite` (`app.gemini.model=${GEMINI_MODEL:gemini-3.5-flash-lite}`)  
**Endpoint:** `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent`  
**Timeout:** `15000 ms`

### 1. Model Availability Finding & Configuration Fix
- **Finding:** Initial live request to `gemini-2.5-flash` returned **HTTP 404** (`"This model models/gemini-2.5-flash is no longer available to new users. Please update your code to use models/gemini-3.5-flash-lite..."`).
- **Resolution:** Updated default `app.gemini.model` in `backend/src/main/resources/application.properties`, `backend/src/test/resources/application.properties`, and `GeminiProperties.java` from `gemini-2.5-flash` to `gemini-3.5-flash-lite`. No `GeminiClient` architecture, DDL, or API contract changes were made.

### 2. Direct `GeminiClient` & Validation Verification
- **Diagnostic HTTP Check (`gemini-3.5-flash-lite`):** HTTP `200`, `latencyMs = 1538`, `usageMetadata = { promptTokenCount: 8, candidatesTokenCount: 9, totalTokenCount: 17 }`.
- **`LiveGeminiVerificationTest.verifiesLiveGeminiConnectivityPromptValidationAndTimeout`:**
  - Direct `GeminiClient.generatePredictionJson` call succeeded (`latencyMs = 1360`, `responseLength = 427`).
  - `GeminiResponseValidator.parseAndValidate` parsed and validated structured JSON into `GeminiPredictionPayload`.
  - Malformed JSON and missing-item payloads threw `CoreApiException` (`502 AI_RESPONSE_INVALID`).
  - `1 ms` timeout configuration threw `CoreApiException` (`502 AI_PROVIDER_FAILED`).

### 3. End-to-End Prediction Workflow Verification (Isolated H2)
- **`LiveGeminiVerificationTest.verifiesEndToEndPredictionWorkflowWithLiveGemini`:**
  - Registered test org/user, created 2 dishes (`Paneer Butter Masala` in `KG`, `Dal Tadka` in `L`), created event, attached dishes, called `POST /api/events/{id}/predictions` (`201 Created`, `latencyMs = 1475`, `predictionBasis = COLD_START`, `modelName = gemini-3.5-flash-lite`, 2 `PredictionItem` rows: `27.000 KG` and `22.500 L`).
  - Verified retrieval via `GET /api/events/{id}/predictions/latest` (`200 OK`, `version = 1`, `stale = false`, `items.length() = 2`).
  - **Database Effects:** Executed against H2 in-memory database (`jdbc:h2:mem:foodwise_test`); zero production `foodwise` TiDB records created or modified.

### 4. Graphify & Codebase Memory Indexing
- **Codebase Memory MCP (`index_repository` full):** Re-indexed `127` files, `1558` nodes, `5230` edges (`status: indexed`). Verified `GeminiClient`, `GeminiProperties`, `GeminiPromptBuilder`, `GeminiResponseValidator`, `PredictionFacade`, and test classes are indexed.
- **Graphify (`graphify . --update --no-viz --code-only`):** Rebuilt code AST graph to `905` nodes, `3004` edges, `38` communities in `graphify-out/graph.json`. (Docs skipped via `--code-only`.)

---

## I. Controlled Migration to Spring AI (`2.1.0`)

**Migration Date:** 2026-12-29  
**Spring Boot Version:** `4.2.1` | **Java Version:** `21` (runtime JDK 23.0.1) | **Hibernate Version:** `7.4.18.Final`  
**Spring AI Version:** `2.1.0` (`spring-ai-bom:2.1.0`, `spring-ai-starter-model-google-genai`)

### 1. Architecture Change (Before vs. After)
- **Before:** `PredictionFacade` -> `GeminiClient` (direct `RestClient` HTTP call to Gemini REST API).
- **After:** `PredictionFacade` -> native Spring AI `ChatClient` (`AiConfig` exposes `@Bean ChatClient` from `ChatClient.Builder`, using `spring-ai-starter-model-google-genai`).
- **Preserved Unchanged:** `HistoricalRetrievalService`, `GeminiPromptBuilder`, `GeminiResponseValidator`, `PredictionInputAssembler`, `PredictionWriter`, `PredictionRetryPolicy`, `PredictionFacade` orchestration, `PredictionController`, all DTOs, entities, DDL, and REST API contracts.

### 2. Files Changed
- `backend/pom.xml` — Added `spring-ai-bom` `2.1.0` (`dependencyManagement`) and `spring-ai-starter-model-google-genai`.
- `backend/src/main/java/com/foodwise/backend/ai/AiConfig.java` — Added `@Bean ChatClient` from auto-configured `ChatClient.Builder`.
- `backend/src/main/java/com/foodwise/backend/prediction/PredictionFacade.java` — Injected native Spring AI `ChatClient` directly; removed custom `GeminiClient`/`AiPredictionClient` layer; preserved `CompletableFuture` timeout enforcement (`app.ai.timeout-ms`), `Usage` token logging, and error classification.
- `backend/src/main/resources/application.properties` & `backend/src/test/resources/application.properties` — Consolidated onto `spring.ai.google.genai.*` (`api-key`, `chat.options.model`, `temperature=0.2`, `response-mime-type=application/json`) and `app.ai.timeout-ms`.
- `backend/src/test/java/com/foodwise/backend/{PredictionIntegrationTest,FeedbackAndHistoryIntegrationTest,LiveGeminiVerificationTest}.java` — Updated to native Spring AI `ChatClient` (stubbed via `ChatClient.create(ChatModel)` in mocked tests, live `ChatClient` in `LiveGeminiVerificationTest`).
- **Removed:** `GeminiProperties.java`, `GeminiClient.java`, `AiPredictionClient.java`, and all `app.gemini.*` properties.

### 3. Verification Evidence
- **Offline Regression Suite (`./mvnw test`):** `35` tests run, `0` failures, `0` errors, `2` skipped (`LiveGeminiVerificationTest` skipped when `GEMINI_API_KEY` is unset).
- **Live Gemini via Spring AI (`./mvnw test -Dtest=LiveGeminiVerificationTest`):** `2 / 2` passed against `gemini-3.5-flash-lite` on H2:
  - Direct call: `latencyMs = 3665`, `promptTokens = 166`, `completionTokens = 136`, `totalTokens = 302`.
  - Timeout (`1 ms`): `502 AI_PROVIDER_FAILED`.
  - End-to-End `POST /api/events/{id}/predictions` -> `GET /api/events/{id}/predictions/latest`: `201 Created` (`latencyMs = 1453`, `promptTokens = 513`, `completionTokens = 259`, `totalTokens = 772`), `200 OK` retrieval.
- **Database Impact:** Zero production `foodwise` TiDB records created or modified.

---

## J. Live API E2E Testing (curl against Running Backend)

**E2E Testing Date:** 2026-12-29  
**Detailed Report:** `docs/FOODWISE_API_E2E_TEST_REPORT.md`  
**Results:** **38 / 40 PASS**, **2 FAIL** (`DISH-05`, `FB-02` — both test-harness payload mismatches), **0 BLOCKED**, **0 NOT IMPLEMENTED**  
- **Real Gemini Verification:** **PASS** — `PRED-01` (`201 Created`, `9760 ms`) and `PRED-03` (`201 Created`, `8953 ms`) invoked `gemini-3.5-flash-lite` via native Spring AI `ChatClient` and returned structured predictions.
- **Database Persistence:** **PASS** — Persisted organizations, users, dishes, events, event dishes, predictions, and prediction items were retrieved consistently.
- **Tenant Isolation:** **PASS** — Org B received `404` on Org A event, prediction, and feedback endpoints and empty lists on Org B dishes and historical records.
- **Known Blockers:** None in backend code. `FB-02` and `DISH-05` require corrected test-script payload fields (`defaultUnit`/`active` and `eventDishId`) to verify feedback-to-history influence on `PRED-03`.
- **Retest Update (2026-12-29):** Re-ran corrected test payloads (`DISH-05R` → `200`, `FB-02R` → `200`, `HCR-01R` → `totalElements: 2`, `PRED-04R` → `201` with `predictionBasis: "HISTORY_BASED"`, `historicalRecordsUsed: 2`, citing Event 1's `actualConsumedPerGuest` `0.143478` and `0.239130 KG`). **10 / 10 retest PASS** (combined: **48 / 50 PASS**, 2 original harness-payload failures resolved on retest). Database environment confirmed as local PostgreSQL default config (`ddl-auto=validate`).


---

## Render Deployment Hardening (CORS, Actuator, Rate Limiting, Docker)

**Status:** Implemented and tested locally; **not yet deployed to Render**.

### Added / Modified Files
- `backend/pom.xml` — Added `spring-boot-starter-actuator` (version managed by Spring Boot `4.2.1`).
- `backend/src/main/resources/application.properties` — Added `server.address=0.0.0.0`, `server.port=${PORT:8080}`, `app.cors.allowed-origins`, `management.endpoints.web.exposure.include=health,info`, `management.endpoint.health.show-details=never`, and `app.rate-limit.*`.
- `backend/src/main/java/com/foodwise/backend/config/SecurityConfig.java` — Added explicit `CorsConfigurationSource` (`allowCredentials=false`), permitted `OPTIONS /**`, `GET /actuator/health`, `GET /actuator/info`, and registered `RateLimitFilter` after `JwtAuthenticationFilter`.
- `backend/src/main/java/com/foodwise/backend/config/RateLimitFilter.java` — Thread-safe in-memory per-instance fixed-window rate limiter with bounded storage, periodic eviction, `429 Too Many Requests`, and `Retry-After` header.
- `backend/Dockerfile` & `backend/.dockerignore` — Multi-stage Java 21 build (`eclipse-temurin:21-jdk-alpine` → `eclipse-temurin:21-jre-alpine`), non-root `foodwise` user, executable JAR.
- `backend/src/test/java/com/foodwise/backend/DeploymentHardeningIntegrationTest.java` — 6 tests covering Actuator health, CORS allowed/disallowed preflight, protected endpoint auth, login rate limiting, and per-user prediction rate limiting.
- `backend/src/test/resources/application.properties` — Defaulted `app.rate-limit.enabled=false` for non-rate-limit integration tests.

### Limitations
- In-memory rate limiting is per JVM instance and resets on restart (not distributed across multiple replicas).
- Docker image build/runtime validation was not executed inside the sandbox because the Docker daemon requires unsandboxed access; run `docker build -t foodwise-backend:local backend/` locally to verify.

### Docker Runtime Verification (Verified 2026-12-29)
- **Image:** `foodwise-backend:local` (non-root user `foodwise`, `239MB` content size)
- **Startup:** `Started BackendApplication in 14.179s` (Java `21.0.13.1`, Tomcat `11.0.30` on port `8080`)
- **Database:** Connected to TiDB Cloud Starter (`PostgreSQL 17.0`, `sslmode=require`); HikariPool started; Hibernate `ddl-auto=validate` passed
- **Actuator:** `GET /actuator/health` → `200 OK`, `{"groups":["liveness","readiness"],"status":"UP"}` (no DB details exposed)
- **CORS:** `http://localhost:5173` preflight → `200 OK`; `https://evil.example` → `403 Forbidden`
- **Auth:** `GET /api/dishes` without JWT → `401 Unauthorized`
- **Rate Limiting:** Verified via `DeploymentHardeningIntegrationTest` (`6/6` passed offline; H2-backed)
- **Cleanup:** Container `foodwise-backend-runtime-test` stopped and removed; image preserved
- **Render Deployment:** **PENDING** (manual deployment not yet performed)
