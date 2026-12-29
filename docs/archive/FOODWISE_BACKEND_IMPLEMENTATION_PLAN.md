# FoodWise — Backend Implementation Plan

**Authoritative Architecture:** `docs/FOODWISE_CORE_MODULE_ARCHITECTURE_v1.3.2.md` (TiDB-Verified v1.3.2)  
**Compatibility Evidence:** `docs/FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md`  
**Stack:** Java 21, Spring Boot `4.2.1`, Spring Data JPA / Hibernate `7.4.18.Final`, Spring Security + JWT (`jjwt 0.12.7`), Maven, TiDB Cloud Starter (PostgreSQL-compatible), Gemini API (direct HTTP from Spring Boot)  
**Date:** 2026-12-29

---

## Phase Progress Summary

| Phase | Status | Completed | Total |
|---|---|---:|---:|
| Phase 0 — Foundation | COMPLETED | 6 | 6 |
| Phase 1 — Core Entities | COMPLETED | 8 | 8 |
| Phase 2 — Business Logic | COMPLETED | 6 | 6 |
| Phase 3 — Gemini Integration | COMPLETED | 6 | 6 |
| Phase 4 — Feedback & History | COMPLETED | 6 | 6 |
| Phase 5 — Testing & Hardening | COMPLETED | 5 | 5 |
| **Total** | **COMPLETED** | **37** | **37** |

---

## 1. Current Backend State & Existing Codebase Audit

### 1.1 Completed Authentication & Foundation
The `backend/` module already implements stateless JWT authentication and organization onboarding:
* **Build & Dependencies (`backend/pom.xml`):**
  * Parent: `spring-boot-starter-parent` `4.2.1`, `java.version=21`.
  * Starters: `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-starter-webmvc`.
  * JWT: `io.jsonwebtoken:jjwt-{api,impl,jackson}` `0.12.7`.
  * DB Drivers: `org.postgresql:postgresql` (`scope=runtime`), `com.h2database:h2` (`scope=test`).
  * Jackson: Spring Boot `4.2.1` uses Jackson 3 (`tools.jackson.databind.*`, as seen in `SecurityConfig` and `GlobalExceptionHandler`).
* **Existing Entities & Repositories:**
  * `com.foodwise.backend.entity.Organization` (`@Table(name = "organizations")`, `Long id` `IDENTITY`, `organizationName`, `organizationType`, `addressLine`, `city`, `state`, `postalCode`, `country`, `createdAt`, `updatedAt`, `@OneToMany users`).
  * `com.foodwise.backend.entity.OrganizationType` (enum: `RESTAURANT`, `CATERING`, `BANQUET_HALL`, `EVENT_ORGANIZER`, `OTHER`).
  * `com.foodwise.backend.entity.User` (`@Table(name = "users")`, `Long id` `IDENTITY`, `@ManyToOne organization` → `organization_id`, `fullName`, `email`, `passwordHash`, `createdAt`, `updatedAt`).
  * `UserRepository` (`findByEmail`, `existsByEmail`) and `OrganizationRepository`.
* **Security & Auth Flow:**
  * `JwtService`: HS256 JWTs with `sub = String.valueOf(userId)`, `iat`, `exp`.
  * `JwtAuthenticationFilter`: Extracts `userId` from Bearer token, verifies `userRepository.existsById(userId)`, and sets `UsernamePasswordAuthenticationToken(userId, null, Collections.emptyList())` in `SecurityContextHolder`. **Important:** Principal is `Long userId`, not `organizationId`.
  * `SecurityConfig`: Stateless sessions, permits `/api/auth/register` and `/api/auth/login`, requires authentication on all other endpoints, returns `401` JSON via `ApiResponse.error(...)`.
  * `AuthController` (`/api/auth/register`, `/api/auth/login`) and `AuthService`.
* **Validation, Error Handling & Config:**
  * Custom validators in `com.foodwise.backend.validation`: `IsoCountryCode`, `NormalizedEmail`, `TrimmedSize`, `Utf8ByteLength`.
  * `ApiResponse<T>` (`success`, `message`, `data`, `errors`).
  * `GlobalExceptionHandler`: Currently catches `DataIntegrityViolationException` globally and returns `409` `"Email is already registered"` — **must be refactored** before core-module DB constraints are introduced.
  * `application.properties`: Uses `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET`, and currently defaults `spring.jpa.hibernate.ddl-auto` to `update`.
  * Existing tests: `BackendApplicationTests`, `JwtServiceTest`, `AuthIntegrationTest`.

### 1.2 Reuse vs. New Additions
* **Reuse:** `User`, `Organization`, `OrganizationType`, `UserRepository`, `OrganizationRepository`, `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig`, `AuthController`, `AuthService`, `ApiResponse<T>`, `TrimmedSize`, `Utf8ByteLength`, `GlobalExceptionHandler` (extended).
* **Modify:**
  * `pom.xml`: Change `org.postgresql:postgresql` from `runtime` to `compile` (needed for `PSQLException` SQLSTATE/constraint inspection); do NOT add Flyway or Liquibase.
  * `application.properties`: Change default `spring.jpa.hibernate.ddl-auto` to `validate`, configure Gemini properties (`app.gemini.*`), `app.history.top-k`, and application time zone (`app.timezone`).
  * `GlobalExceptionHandler`: Keep `/api/auth/**` on `ApiResponse` for backward compatibility, and add structured v1.3.2 §13.6 `CoreErrorResponse` mapping + safe SQLSTATE/constraint-name classification without leaking internal DB details.
  * `UserRepository`: Add `findOrganizationIdById(Long userId)` (`@Query("select u.organization.id from User u where u.id = :userId")`) for lightweight tenant resolution.

---

## 2. Target Backend Package Structure

Extending `com.foodwise.backend`:
* `common.tenant` — `TenantContextService` (resolves `userId` & `organizationId` from `SecurityContextHolder` + `UserRepository`), `AuthenticatedTenant` record.
* `common.db` — `PgErrorClassifier` (structured `getConstraint()` first, safe `getMessage()` fallback second per v1.3.2 §15.3), `TransactionLockHelper` (`SET LOCAL lock_timeout = '3s'`).
* `common.time` — `Clock` bean configuration.
* `common.util` — `UnitConversionUtil`.
* `dish` — `Dish`, `DishCategory`, `FoodType`, `CanonicalUnit`, `DishRepository`, `DishService`, `DishController`, DTOs.
* `event` — `Event`, `EventDish`, `EventStatus`, `EventType`, `MealType`, `ServingStyle`, `DishServingStatus`, `OtherCategoryCounts`, `MenuSnapshotBuilder`, `EventRepository`, `EventDishRepository`, `EventService`, `EventController`, DTOs.
* `prediction` — `Prediction`, `PredictionItem`, `PredictionStatus`, `PredictionBasis`, `ConfidenceLevel`, `PredictionRepository`, `PredictionItemRepository`, `PredictionInputAssembler`, `PredictionWriter`, `PredictionRetryPolicy`, `PredictionFacade`, `PredictionController`, DTOs.
* `ai` — `GeminiClient` (Spring `RestClient` / `WebClient` HTTP call to Gemini API), `GeminiProperties`, `GeminiPromptBuilder`, `GeminiResponseValidator`, structured output DTOs.
* `feedback` — `FeedbackService`, `FeedbackController`, `FeedbackPatchRequest` (presence-tracking setters or `JsonNode` for omitted vs. `null` `predictionId`), `FeedbackResponse`, `FeedbackDetailResponse`.
* `history` — `HistoricalConsumptionRecord`, `FeatureSource`, `HistoricalConsumptionRecordRepository`, `HistoricalRetrievalService`, `HistoricalRecordSyncService`, `DerivedMetricsCalculator`, `MlEligibilityEvaluator`, `HistoricalRecordController`, DTOs.

---

## 3. Database Schema Rollout Strategy (Preserving Existing `foodwise` Data)

The live `foodwise` database already contains `organizations` (1 row) and `users` (1 row). **Never drop, truncate, or alter existing auth tables destructively.**

1. **Schema Setup Tooling:** Use versioned SQL DDL (`backend/src/main/resources/db/schema/v1.3.2_core_module.sql`) applied non-destructively via JDBC/SQL script. Do **NOT** introduce Flyway or Liquibase, and do **NOT** use Hibernate `ddl-auto=update`.
2. **Preserve Existing Auth Tables:**
   * `v1.3.2_core_module.sql` contains **only** the 6 new core tables, indexes, `ALTER TABLE events ADD CONSTRAINT fk_events_feedback_prediction`, `enforce_event_lineage_lock()`, and `trg_events_lineage_lock` from v1.3.2 Section 6. Existing `organizations` and `users` tables are untouched.
3. **v1.3.2 TiDB-Verified DDL Rules:**
   * `enforce_event_lineage_lock()` MUST use `USING ERRCODE = '23514'` and include `'trg_events_lineage_lock'` in the exception message.
   * Keep `GENERATED BY DEFAULT AS IDENTITY`, `JSONB` defaults, `CHECK` constraints, composite FKs, circular FK, `ON UPDATE RESTRICT`, and `uq_predictions_one_latest` unchanged (all passed in `foodwise_migration_test`).
4. **Hibernate Validation:** Set `spring.jpa.hibernate.ddl-auto=validate` in `application.properties` (verified with Hibernate `7.4.18.Final` in compatibility testing).
5. **Pre-Rollout Gate:** Verify existing `foodwise` database name, `organizations` and `users` tables, and non-existence of core tables before applying `v1.3.2_core_module.sql`.

---

## 4. Implementation Order (Entities, Repositories, Services, Controllers)

### 4.1 Entity Implementation Order
Map all FK columns as scalar `Long` fields per v1.3.2 §17 (avoiding `@ManyToOne` across overlapping composite FKs); use `@JdbcTypeCode(SqlTypes.JSON)` for `JSONB`, `Instant` for `TIMESTAMPTZ`, `BigDecimal` for `DECIMAL`, `Short` for `SMALLINT`, and Hibernate `@PrePersist`/`@PreUpdate` for `updated_at` (with explicit `updatedAt` in bulk JPQL updates):
1. `Dish` (`dishes`)
2. `Event` (`events`)
3. `EventDish` (`event_dishes`)
4. `Prediction` (`predictions`)
5. `PredictionItem` (`prediction_items`)
6. `HistoricalConsumptionRecord` (`historical_consumption_records`)

### 4.2 Repository Implementation Order
1. Extend `UserRepository` (`findOrganizationIdById`).
2. `DishRepository` (`findByIdAndOrganizationId`, `findByOrganizationIdAndActive`, `existsByOrganizationIdAndNormalizedName`).
3. `EventRepository` (`findByIdAndOrganizationId`, `@Lock(LockModeType.PESSIMISTIC_WRITE) lockByIdAndOrg`).
4. `EventDishRepository` (`findByEventIdAndOrganizationId`, `findByIdAndEventIdAndOrganizationId`, `existsByDishIdAndOrganizationId`, `existsByPredictionItemOrHcr` / reference checks for `DELETE`).
5. `PredictionRepository` (`findTopByEventIdAndOrganizationIdAndIsLatestTrue`, `findMaxVersionByEventId`, `retireLatestForEvent` bulk update setting `isLatest = false, updatedAt = :now`).
6. `PredictionItemRepository` (`findByPredictionIdAndOrganizationId`, `findByPredictionIdAndEventDishId`).
7. `HistoricalConsumptionRecordRepository` (SQL-first org-scoped retrieval for Gemini context with `event_date < :targetEventDate` and `event_id <> :targetEventId`, plus filtered/paginated `GET /api/historical-records` query).

### 4.3 Tenant Isolation, Locking, Retries & Exception Handling
* **Tenant Isolation (`TenantContextService`):** Extracts `Long userId` from `SecurityContextHolder`, resolves `organizationId` from `UserRepository` (throws `401` if user missing). Request DTOs never accept `organizationId`; every query and write scopes by the resolved `organizationId`.
* **Locking & Timeouts:** Write transactions for `Event`, `EventDish`, `Prediction`, and `Feedback` acquire `EventRepository.lockByIdAndOrg(eventId, orgId)` (`SELECT ... FOR UPDATE`) after executing `SET LOCAL lock_timeout = '3s'`.
* **Retry Policy (`PredictionFacade`):** Non-transactional (`Propagation.NEVER`). Reads input in read-only tx, calls `GeminiClient` outside any transaction/lock, then runs `PredictionWriter.persist(...)` in `REQUIRES_NEW` (`READ_COMMITTED`), retrying **only** `SQLSTATE 23505` on `uq_predictions_event_version` (up to 3 attempts with jittered backoff).
* **Constraint-Name Extraction (`PgErrorClassifier`):** Walks cause chain for `PSQLException`, checks `getServerErrorMessage().getConstraint()` first, falls back to matching known quoted constraint names in `getMessage()`, and maps to v1.3.2 §13.6 status/codes without exposing raw SQL/DB text to clients.

---

## 5. Phase-Wise Milestones & Task Checklist

Status legend: `[ ] NOT STARTED` | `[~] IN PROGRESS` | `[x] COMPLETED` | `[!] BLOCKED` | `[-] DEFERRED`

### Phase 0 — Foundation and Existing Backend Integration
* **Objective:** Set up SQL-based schema DDL, `ddl-auto=validate`, `TenantContextService`, `Clock`, `PgErrorClassifier`, and v1.3.2 error handling without breaking existing auth tests.
* **Tasks:**
  * `[x] COMPLETED` **0.1** Update `backend/pom.xml`: change `org.postgresql:postgresql` to `compile` scope (for `PSQLException` inspection); no Flyway/Liquibase.
  * `[x] COMPLETED` **0.2** Update `backend/src/main/resources/application.properties`: set `spring.jpa.hibernate.ddl-auto=validate`, add `app.gemini.*`, `app.history.top-k`, and `app.timezone`.
  * `[x] COMPLETED` **0.3** Create versioned SQL DDL `backend/src/main/resources/db/schema/v1.3.2_core_module.sql` and non-destructively verify/apply it to `foodwise` (after verifying DB name, `organizations`, `users`, and absence of core tables).
  * `[x] COMPLETED` **0.4** Implement `ClockConfig`, `UserRepository.findOrganizationIdById`, `TenantContextService`, and `TransactionLockHelper` (`SET LOCAL lock_timeout = '3s'`).
  * `[x] COMPLETED` **0.5** Implement `PgErrorClassifier` (structured `getConstraint()` first, safe quoted constraint-name message fallback), `CoreErrorResponse` (v1.3.2 §13.6), domain exception hierarchy, and `GlobalExceptionHandler` updates (preserving `/api/auth/**` `ApiResponse`).
  * `[x] COMPLETED` **0.6** Verify compilation, existing auth regression tests (`AuthIntegrationTest`, `JwtServiceTest`, `BackendApplicationTests`), and `PgErrorClassifier` unit tests.
* **DoD:** App compiles and starts cleanly with `ddl-auto=validate`, all existing auth tests + `PgErrorClassifier` unit tests pass, and `foodwise` schema is verified.

### Phase 1 — Core Entities and Repositories
* **Objective:** Implement the 6 core entities, enums, and repositories matching v1.3.2 DDL.
* **Tasks:**
  * `[x] COMPLETED` **1.1** Create core domain enums (`DishCategory`, `FoodType`, `CanonicalUnit`, `EventStatus`, `EventType`, `MealType`, `ServingStyle`, `DishServingStatus`, `PredictionStatus`, `PredictionBasis`, `ConfidenceLevel`, `FeatureSource`).
  * `[x] COMPLETED` **1.2** Implement `Dish` entity and `DishRepository`.
  * `[x] COMPLETED` **1.3** Implement `Event` entity and `EventRepository` (including `@Lock(PESSIMISTIC_WRITE) lockByIdAndOrg`).
  * `[x] COMPLETED` **1.4** Implement `EventDish` entity and `EventDishRepository`.
  * `[x] COMPLETED` **1.5** Implement `Prediction` and `PredictionItem` entities and repositories (`retireLatest` bulk update setting `latest = false, updatedAt = :now`).
  * `[x] COMPLETED` **1.6** Implement `HistoricalConsumptionRecord` entity and `HistoricalConsumptionRecordRepository`.
  * `[x] COMPLETED` **1.7** Verify Hibernate `ddl-auto=validate` against TiDB/PostgreSQL schema.
  * `[x] COMPLETED` **1.8** Add repository/entity tests verifying JSONB, `BigDecimal`/`Short`/`Instant` mappings, and locking queries.
* **DoD:** All 6 entities validate cleanly against v1.3.2 schema and repository tests pass.

### Phase 2 — Core Business Logic (Dish, Event & EventDish)
* **Objective:** Implement Main-Course dish catalog CRUD, Event lifecycle (`PLANNED`, `PREDICTED`, `COMPLETED`, `CANCELLED`), `planned_menu_snapshot_json`, category-wise counts, and `EventDish` add/remove rules.
* **Tasks:**
  * `[x] COMPLETED` **2.1** Implement `UnitConversionUtil` and `MenuSnapshotBuilder`.
  * `[x] COMPLETED` **2.2** Implement Dish management (`DishService`, `DishController`, DTOs: `POST /api/dishes`, `GET /api/dishes`, `PUT /api/dishes/{id}`, normalized name uniqueness, `DEFAULT_UNIT_LOCKED`).
  * `[x] COMPLETED` **2.3** Implement Event management (`EventService`, `EventController`, DTOs: `POST /api/events`, `GET /api/events/{id}`, `PUT /api/events/{id}`, `POST /api/events/{id}/cancel`, snapshot idempotency).
  * `[x] COMPLETED` **2.4** Implement `EventDish` menu composition (`POST /api/events/{id}/dishes`, `DELETE /api/events/{id}/dishes/{eventDishId}` hard delete vs `REMOVED`, `addedAfterPrediction` derivation).
  * `[x] COMPLETED` **2.5** Enforce tenant isolation, transaction boundaries (`TransactionLockHelper`), and validation across Dish & Event.
  * `[x] COMPLETED` **2.6** Write unit & integration tests for Dish, Event, and EventDish workflows.
* **DoD:** Dish, Event, and EventDish endpoints pass all validation, tenant-isolation, unit-lock, and lifecycle tests.

### Phase 3 — Gemini Prediction Integration
* **Objective:** Implement SQL-first org-scoped historical retrieval, Gemini API integration, response validation, and locked prediction persistence with retry.
* **Tasks:**
  * `[x] COMPLETED` **3.1** Implement `HistoricalRetrievalService` (SQL-first, org-scoped, `event_date < targetDate`, `event_id <> targetId`, excluding `REMOVED`/unserved leakage).
  * `[x] COMPLETED` **3.2** Implement `GeminiProperties`, `GeminiPromptBuilder`, `GeminiClient` (Spring `RestClient` HTTP call, configurable model & timeout), and `GeminiResponseValidator`.
  * `[x] COMPLETED` **3.3** Implement `PredictionInputAssembler` and `PredictionWriter` (`REQUIRES_NEW`, `READ_COMMITTED`, `retireLatest`, `Prediction` + `PredictionItem` persistence, `FAILED` persistence).
  * `[x] COMPLETED` **3.4** Implement `PredictionFacade` and `PredictionRetryPolicy` (non-transactional, retries only `SQLSTATE 23505` on `uq_predictions_event_version` up to 3 attempts).
  * `[x] COMPLETED` **3.5** Implement `PredictionController` and DTOs (`POST /api/events/{id}/predictions`, `GET /api/events/{id}/predictions/latest`).
  * `[x] COMPLETED` **3.6** Write unit & integration tests for historical retrieval, Gemini mocked responses (`HISTORY_BASED`/`PARTIAL_HISTORY`/`COLD_START`), failure persistence (`502`), `INPUT_CHANGED` (`409`), feedback-started block (`409`), and retry policy.
* **DoD:** Predictions persist atomically with frozen snapshots, no post-event leakage, and verified retry behavior.

### Phase 4 — Feedback and Historical Records
* **Objective:** Implement partial/complete feedback patches, revision history, immutable lineage locking, derived metrics, HCR upsert, ML eligibility evaluation, and filtered HCR query API.
* **Tasks:**
  * `[x] COMPLETED` **4.1** Implement `DerivedMetricsCalculator` and `MlEligibilityEvaluator`.
  * `[x] COMPLETED` **4.2** Implement `HistoricalRecordSyncService` (HCR upsert, `feature_source`, `features_verified_pre_event`, lineage consistency).
  * `[x] COMPLETED` **4.3** Implement `FeedbackService` (patch semantics distinguishing omitted vs `null` `predictionId`, `expectedFeedbackRevision`, `LINEAGE_LOCKED`, `saveAndFlush` event before HCR upsert, completion transition).
  * `[x] COMPLETED` **4.4** Implement `FeedbackController` & DTOs (`PUT /api/events/{id}/feedback`, `GET /api/events/{id}/feedback`).
  * `[x] COMPLETED` **4.5** Implement `HistoricalRecordController` & DTOs (`GET /api/historical-records` with `mlEligibleOnly`, `requirePredictionLineage`, `dishId`, `fromDate`, `toDate`, pagination `size <= 500`).
  * `[x] COMPLETED` **4.6** Write unit & integration tests for feedback revisions, `FEEDBACK_REVISION_CONFLICT`, `LINEAGE_LOCKED`, derived metrics, HCR sync, ML eligibility, and historical records API.
* **DoD:** Feedback revisions, HCR sync, ML eligibility, and historical records API match v1.3.2 §9–§14.

### Phase 5 — Testing and Hardening
* **Objective:** Execute full end-to-end, tenant-isolation, security, and TiDB concurrency test suite and finalize documentation.
* **Tasks:**
  * `[x] COMPLETED` **5.1** Execute full unit test suite across all utilities, classifiers, validators, calculators, and retry policy.
  * `[x] COMPLETED` **5.2** Execute API & tenant-isolation security integration tests (`MockMvc` + JWT + cross-org checks).
  * `[x] COMPLETED` **5.3** Execute TiDB PostgreSQL-compatible database integration tests (constraints, `ddl-auto=validate`, trigger `trg_events_lineage_lock`, `SELECT FOR UPDATE`, `lock_timeout`, concurrent `POST /predictions` retry) against an isolated test database.
  * `[x] COMPLETED` **5.4** Verify Gemini failure handling, error envelope hygiene (no leaked SQL/secrets), and auth regression suite.
  * `[x] COMPLETED` **5.5** Finalize `FOODWISE_BACKEND_IMPLEMENTATION_PLAN.md` and `FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md` with complete verification evidence.
* **DoD:** All unit, integration, security, and concurrency tests pass; no `ddl-auto=update` in any non-test profile; both docs synchronized.

---

## 6. Testing Strategy
* **Unit Tests:** `UnitConversionUtil`, `DerivedMetricsCalculator`, `MlEligibilityEvaluator`, `GeminiResponseValidator`, `PgErrorClassifier` (including TiDB `null` `getConstraint()` fallback), `PredictionRetryPolicy`.
* **Repository / DB Tests:** Run against PostgreSQL / isolated TiDB schema (not H2 alone, since H2 does not validate `JSONB`, partial unique indexes, or PL/pgSQL triggers).
* **API / Security Integration Tests:** `@SpringBootTest` + `MockMvc` verifying JWT enforcement (`401`), cross-org isolation (`404`/`409`), and all v1.3.2 API contracts.
* **Concurrency Tests:** Multi-threaded tests against TiDB/PostgreSQL verifying `SELECT ... FOR UPDATE`, `lock_timeout` (`55P03`), and concurrent `POST /predictions` version retry (`23505`).

---

## 7. Risks, Assumptions & Unresolved Decisions

| # | Item | Impact / Action Needed |
|---|---|---|
| 1 | **Error Envelope Alignment:** Existing `AuthController` / `GlobalExceptionHandler` uses `ApiResponse<T>` (`success`, `message`, `data`, `errors`), while v1.3.2 §13.6 specifies `{ timestamp, status, code, message, details }`. | **Decision Needed:** Either standardize core endpoints on §13.6 `CoreErrorResponse` (keeping `/api/auth/**` on `ApiResponse` for frontend compatibility) or extend `ApiResponse` with `code`/`timestamp`/`details`. |
| 2 | **Migration Runner:** `psql` is not installed locally and `pom.xml` has no Flyway/Liquibase dependency yet. | **Decision Needed:** Confirm adding `flyway-core` + `flyway-database-postgresql` with `baseline-on-migrate=true` for `foodwise`. |
| 3 | **Gemini Model & API Key Configuration:** Model name, timeout, and `GEMINI_API_KEY` env var are not yet in `application.properties` or `.env`. | **Decision Needed:** Confirm Gemini model ID (e.g., `gemini-2.5-flash`), structured JSON output schema support, and request timeout budget. |
| 4 | **Domain Enums & Time Zone:** `event_type`, `meal_type`, `serving_style`, `food_type` allowed values and application time zone (`app.timezone`, used for `features_cutoff_at`) are application-owned. | **Decision Needed:** Confirm exact enum lists and single configured time zone before Phase 2/3. |
| 5 | **TiDB Cloud Public Preview Evolution:** TiDB PG-compatible mode is in public preview; future TiDB upgrades could change PGwire `getConstraint()` behavior. | Mitigated by `PgErrorClassifier` checking structured metadata first and falling back to message parsing. |
