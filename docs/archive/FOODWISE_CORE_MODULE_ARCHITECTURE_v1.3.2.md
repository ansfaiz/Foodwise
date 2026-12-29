# FOODWISE_CORE_MODULE_ARCHITECTURE_v1.3.2.md

**Version:** 1.3.2 (TiDB-Verified Revision of v1.3.1)
**Date:** 2026-12-29
**Target Stack:** Java 21, Spring Boot 4.2.1, Spring Data JPA / Hibernate 7.4.18.Final, Spring Security (JWT), Maven
**Database Target:** TiDB Cloud Starter (PostgreSQL-compatible public preview) & PostgreSQL 16+
**Scope:** FoodWise Core Module: entities, main-course menu composition, row-wise ML-ready history, Gemini prediction, feedback revisions, multi-tenancy, concurrency, REST APIs and DDL

Items marked **[ASSUMPTION]** could not be verified from the v1.2 source. Items marked **[VERIFY]** must be checked against the real repository or database. Both are collected in Section 20.

---

## Revision History

| Version | Date | Summary |
| :--- | :--- | :--- |
| 1.0 | Initial | Six-entity core, SQL-first Gemini retrieval, row-wise ML dataset. |
| 1.1 | 2026-12-29 | Main-course tracking with non-main counts, planned/actual snapshots, `feedback_prediction_id`, feedback revisions. |
| 1.2 | 2026-12-29 | Lineage, ML eligibility default, locking, partial feedback, delete policy and compatibility notes. |
| **1.3** | 2026-12-29 | Database-enforced tenant, event and lineage consistency; corrected ERD; safe retry; defined partial feedback; lineage-independent ML eligibility; leakage controls; single `updated_at` strategy. |
| **1.3.1** | 2026-12-29 | Verified pre-event features for ML; soft removal of referenced menu lines; database-guarded lineage lock and units; retry limited to version-allocation conflicts; one definition of `added_after_prediction`. |
| **1.3.2** | 2026-12-29 | **TiDB-verified revision.** Evidence-backed adaptations from isolated TiDB Cloud Starter (PG-compatible) testing: numeric `ERRCODE = '23514'` in `enforce_event_lineage_lock()`, message-based constraint-name fallback for `PSQLException`, and updated compatibility matrix. |

### Corrections in v1.3.2

| # | Finding in TiDB Compatibility Testing | v1.3.2 adaptation | Section |
| :--- | :--- | :--- | :--- |
| T1 | `RAISE EXCEPTION ... USING ERRCODE = 'check_violation'` failed at runtime with `SQLSTATE 42704` (`unrecognized exception condition "check_violation"`). | Use numeric `USING ERRCODE = '23514'` and include `trg_events_lineage_lock` in the exception message. | 6, 16 |
| T2 | `PSQLException.getServerErrorMessage().getConstraint()` returned `null` on TiDB PG-compatible errors, while constraint names appeared in `SQLException.getMessage()`. | Check structured metadata first (`server.getConstraint()`), fall back to safe message parsing for known constraint names, and never expose raw DB error text to API clients. | 15.3, 16 |
| T3 | All other tested DDL/DML/concurrency/Hibernate features passed in `foodwise_migration_test`. | Updated Section 16 and Section 20 to reflect verified TiDB Cloud Starter PG-compatible behavior. | 16, 20 |

### Corrections in v1.3.1

| # | Problem in v1.3 | v1.3.1 correction | Section |
| :--- | :--- | :--- | :--- |
| A | Feedback-time snapshots could be ML eligible without proof they predated the event. | Server capture time must precede the event-date cutoff, for both feature sources. | 10.3, 11 |
| B | No defined way to remove a menu line that predictions reference. | `DELETE` hard-deletes unreferenced lines and marks referenced ones `REMOVED`; event `PUT` never touches lines. | 8.4, 13.2 |
| C | A "no prediction" lock was protected by service code only. | Trigger `trg_events_lineage_lock` plus service rules. | 6, 9.1 |
| D | Units were not tied across Dish, EventDish, item and HCR. | Composite FKs include the unit. | 6, 14.1 |
| E | Retry was chosen by broad exception type. | Only SQLSTATE `23505` on `uq_predictions_event_version` is retried. | 15.3 |
| F | `added_after_prediction` was ambiguous across versions; `unplanned` was not stored. | One formula; `unplanned` column added. | 9.3 |
| G | Entity property names behind the bulk update were not shown. | Entity mapping added and aligned. | 15.5 |

### Corrections in v1.3

| # | Problem in v1.2 | v1.3 correction | Section |
| :--- | :--- | :--- | :--- |
| 1 | ERD drew Event–feedback-Prediction as one Prediction to many Events. | Each Event selects zero or one of its own Predictions. | 4 |
| 2 | `feedback_prediction_id` could point to another event's prediction. | Composite FK `(organization_id, id, feedback_prediction_id)`. | 6 |
| 3 | PredictionItem could reference another event's EventDish. | `event_id` carried on the item; two composite FKs share it; `event_dish_id` is `NOT NULL`. | 6 |
| 4 | HCR references could contradict each other. | Composite FKs tie event, dish, EventDish, Prediction, item and the event's locked prediction. | 6 |
| 5 | CHECK allowed prediction ID and version without an item ID. | All three NULL or all three populated. | 6 |
| 6 | `EventDish` tenancy relied only on service code. | `organization_id` added with composite FKs, so it cannot drift. | 6, 7 |
| 7 | Stored version could differ from the referenced prediction. | Version is part of the composite FK. | 6 |
| 8 | No database guarantee of one latest prediction. | Partial unique index. | 6 |
| 9 | Retry could run inside an aborted transaction. | Retry loop outside; new transaction per attempt. | 15 |
| 10 | Multi-dish partial feedback was undefined. | Patch semantics, resolution rule, upsert and completion rules. | 9 |
| 11 | NULL, zero, removed and never-served overlapped. | State matrix plus CHECK constraints. | 9 |
| 12 | ML eligibility required a prediction. | Lineage is a separate, optional dataset filter. | 11 |
| 13 | Features could absorb post-event edits or future rows. | Frozen pre-event inputs, `feature_source`, point-in-time retrieval. | 10, 12 |
| 14 | `updated_at` mixed Hibernate and optional triggers. | Hibernate only, with explicit handling of bulk updates. | 15 |
| 15 | TiDB guidance was generic. | MySQL-compatible and PostgreSQL-compatible Starter are separated. | 16 |
| + | `absolute_percentage_error DECIMAL(8,4)` overflows when actual consumption is tiny. | Widened to `DECIMAL(20,4)`, as is `waste_ratio`. | 6 |
| + | Retrieval could return the target event or later events. | Temporal and self-exclusion filters. | 10 |
| + | Hibernate statement order can violate the new constraints. | Explicit flush and bulk-update rules. | 15, 17 |

### Behavior changes from v1.2 to note
* Predictions cannot be generated once feedback has started (`409`).
* `addedAfterPrediction` is derived by the server, not accepted from the client.
* Feedback `PUT` has patch semantics and requires `expectedFeedbackRevision`.
* `PUT /api/events/{id}` and `POST /api/events/{id}/cancel` are added so that planned-data edits and the `CANCELLED` status have an API.

Introduced in v1.3.1:
* A no-prediction row is ML eligible only if its features are verified as pre-event.
* `DELETE /api/events/{id}/dishes/{eventDishId}` is added so that dish removal has an API.
* A dish's `default_unit` cannot change once any event uses the dish.

---

## 1. Project Definition and Executive Summary

FoodWise is an AI-assisted food consumption prediction and food-waste reduction platform for hostels, restaurants, hotels, corporate canteens, banquet halls and catering organizations.

1. An organization creates an upcoming event with event details and expected guest count.
2. It selects individual Main Course dishes and gives category-wise counts for other food categories.
3. The Spring Boot backend retrieves that organization's relevant history using SQL.
4. It computes statistics and sends event details and history to Gemini.
5. Gemini returns structured dish-wise consumption predictions.
6. After the event, the organization submits actual guest count, prepared, consumed and leftover quantities, and menu changes.
7. The backend creates or updates historical records holding prediction-time features, actual outcomes and derived metrics.
8. These records support later Gemini predictions and eventual supervised ML training.

**Gemini does not learn from the database.** The backend retrieves the updated records and includes them in each new request.

The module reuses the existing `Organization` and `User` entities and adds six: `Dish`, `Event`, `EventDish`, `Prediction`, `PredictionItem`, `HistoricalConsumptionRecord` (HCR).

---

## 2. Technology and Architecture Decisions

* **Backend:** Java 21, Spring Boot, Spring Data JPA / Hibernate, Spring Security (JWT), Maven.
* **AI:** Direct Gemini API calls from Spring Boot with structured JSON output. No custom model, Python service, vector database, embeddings, LangChain, Spring AI vector store or RAG infrastructure.
* **Retrieval:** SQL-first, organization-scoped, configurable `topK`, default `7`.
* **Authentication:** Existing `Organization` and `User` are reused unchanged. `organization_id` always comes from the authenticated principal.
* **Menu:** Main Course dishes are tracked individually (identity and quantities). `STARTER`, `DESSERT`, `BEVERAGE`, `SALAD`, `ACCOMPANIMENT` and `OTHER` are integer counts only.
* **Snapshots:** `planned_menu_snapshot_json` (pre-event) and `actual_menu_snapshot_json` (post-event) stay separate.
* **Time:** Timestamps are `TIMESTAMPTZ` / `Instant` in UTC. `event_date` is a local date in the organization's time zone **[ASSUMPTION: one configured application time zone]**.

---

## 3. Entity Responsibilities

| Entity | Table | Responsibility | Mutability and deletion |
| :--- | :--- | :--- | :--- |
| `Organization` (existing) | `organizations` | Tenant root. | Untouched by this module. |
| `User` (existing) | `users` | Authenticated actor for audit fields. | Untouched by this module. |
| `Dish` | `dishes` | Organization's Main Course catalog. | Soft-archive with `active = false`. |
| `Event` | `events` | Meal metadata, guests, status, snapshots, revision log, locked feedback prediction. | Cancel rather than delete. Hard delete only if `PLANNED` with no predictions or feedback (delete its EventDishes first, in the same transaction). |
| `EventDish` | `event_dishes` | One main-course line of one event, with serving status and outcomes. | Hard-deleted only when unreferenced; otherwise marked `REMOVED` (Section 8.4). |
| `Prediction` | `predictions` | One versioned Gemini run. | Immutable except `is_latest` and `updated_at`. |
| `PredictionItem` | `prediction_items` | Per-dish forecast. | Immutable. |
| `HistoricalConsumptionRecord` | `historical_consumption_records` | One row per `(event, dish)` outcome, for retrieval and ML. | Upserted with revision history; never hard-deleted. |

---

## 4. Entity Relationship Diagram

Composite keys are summarized as relationship lines; Section 6 is authoritative for their columns.

```mermaid
erDiagram
    ORGANIZATIONS ||--o{ USERS : employs
    ORGANIZATIONS ||--o{ DISHES : owns
    ORGANIZATIONS ||--o{ EVENTS : hosts
    ORGANIZATIONS ||--o{ EVENT_DISHES : scopes
    ORGANIZATIONS ||--o{ PREDICTIONS : owns
    ORGANIZATIONS ||--o{ PREDICTION_ITEMS : scopes
    ORGANIZATIONS ||--o{ HISTORICAL_CONSUMPTION_RECORDS : owns

    USERS |o--o{ EVENTS : creates
    USERS |o--o{ PREDICTIONS : requests

    EVENTS ||--o{ EVENT_DISHES : has_menu_line
    DISHES ||--o{ EVENT_DISHES : appears_in

    EVENTS ||--o{ PREDICTIONS : has_runs
    EVENTS |o--o| PREDICTIONS : selects_for_feedback
    PREDICTIONS ||--o{ PREDICTION_ITEMS : contains
    EVENT_DISHES ||--o{ PREDICTION_ITEMS : forecast_by
    DISHES ||--o{ PREDICTION_ITEMS : forecast_for

    EVENTS ||--o{ HISTORICAL_CONSUMPTION_RECORDS : summarized_by
    DISHES ||--o{ HISTORICAL_CONSUMPTION_RECORDS : measured_in
    EVENT_DISHES ||--o| HISTORICAL_CONSUMPTION_RECORDS : source_line
    PREDICTIONS |o--o{ HISTORICAL_CONSUMPTION_RECORDS : lineage
    PREDICTION_ITEMS |o--o| HISTORICAL_CONSUMPTION_RECORDS : item_lineage

    DISHES {
        bigint id PK
        bigint organization_id FK
        varchar name
        varchar normalized_name
        varchar category
        varchar food_type
        jsonb taste_tags_json
        varchar default_unit
        decimal standard_portion_qty
        varchar description
        boolean active
        timestamptz created_at
        timestamptz updated_at
    }
    EVENTS {
        bigint id PK
        bigint organization_id FK
        bigint created_by_user_id FK
        bigint feedback_prediction_id FK
        varchar name
        date event_date
        varchar event_type
        varchar meal_type
        varchar serving_style
        boolean is_festival_or_holiday
        integer expected_guest_count
        integer actual_guest_count
        varchar status
        varchar notes
        jsonb planned_menu_snapshot_json
        timestamptz planned_snapshot_captured_at
        jsonb actual_menu_snapshot_json
        integer feedback_revision
        jsonb feedback_revision_history_json
        timestamptz feedback_submitted_at
        varchar feedback_notes
        timestamptz created_at
        timestamptz updated_at
    }
    EVENT_DISHES {
        bigint id PK
        bigint organization_id FK
        bigint event_id FK
        bigint dish_id FK
        varchar unit
        decimal planned_portion_qty
        varchar notes
        boolean unplanned
        boolean added_after_prediction
        varchar serving_status
        decimal prepared_quantity
        decimal actual_consumed_quantity
        decimal leftover_quantity
        varchar outcome_notes
        timestamptz created_at
        timestamptz updated_at
    }
    PREDICTIONS {
        bigint id PK
        bigint organization_id FK
        bigint event_id FK
        bigint requested_by_user_id FK
        integer version
        boolean is_latest
        varchar status
        varchar prediction_basis
        integer historical_records_used
        integer expected_guest_count_snapshot
        jsonb planned_menu_snapshot_json
        varchar model_name
        varchar prompt_version
        varchar overall_confidence
        varchar failure_reason
        timestamptz generated_at
        timestamptz created_at
        timestamptz updated_at
    }
    PREDICTION_ITEMS {
        bigint id PK
        bigint organization_id FK
        bigint event_id FK
        bigint prediction_id FK
        bigint event_dish_id FK
        bigint dish_id FK
        decimal estimated_consumption
        varchar unit
        varchar confidence
        varchar reasoning
        jsonb assumptions_json
        timestamptz created_at
        timestamptz updated_at
    }
    HISTORICAL_CONSUMPTION_RECORDS {
        bigint id PK
        bigint organization_id FK
        bigint event_id FK
        bigint dish_id FK
        bigint event_dish_id FK
        bigint prediction_id FK
        bigint prediction_item_id FK
        integer prediction_version
        varchar feature_source
        timestamptz features_captured_at
        timestamptz features_cutoff_at
        boolean features_verified_pre_event
        date event_date
        smallint day_of_week
        smallint month_of_year
        varchar event_type
        varchar meal_type
        varchar serving_style
        boolean is_festival_or_holiday
        varchar dish_category
        varchar food_type
        jsonb taste_tags_json
        varchar canonical_unit
        integer expected_guest_count
        integer actual_guest_count
        integer guest_count_variance
        jsonb planned_menu_snapshot_json
        jsonb actual_menu_snapshot_json
        boolean added_after_prediction
        varchar serving_status
        decimal predicted_consumption_qty
        decimal prepared_quantity
        decimal actual_consumed_quantity
        decimal leftover_quantity
        decimal signed_prediction_error
        decimal absolute_error
        decimal absolute_percentage_error
        decimal actual_consumed_per_guest
        decimal waste_ratio
        decimal unaccounted_quantity
        jsonb data_quality_flags_json
        boolean is_ml_eligible
        integer feedback_revision
        jsonb feedback_revision_history_json
        timestamptz feedback_submitted_at
        timestamptz created_at
        timestamptz updated_at
    }
```

---

## 5. Data Dictionary

"Req" means `NOT NULL`. All `id` columns are generated `BIGINT` primary keys.

### 5.1 `dishes`

| Column | Type | Req | Meaning and rule |
| :--- | :--- | :---: | :--- |
| `id` | BIGINT | Y | Primary key. |
| `organization_id` | BIGINT | Y | Owning tenant. |
| `name` | VARCHAR(120) | Y | Display name. |
| `normalized_name` | VARCHAR(120) | Y | Trimmed, single-spaced, lower-cased (`Locale.ROOT`); unique per organization. |
| `category` | VARCHAR(24) | Y | Always `MAIN_COURSE`. |
| `food_type` | VARCHAR(16) | Y | For example `VEG` **[ASSUMPTION: enum owned by application]**. |
| `taste_tags_json` | JSONB | Y | Array of strings. |
| `default_unit` | VARCHAR(16) | Y | `KG`, `L` or `PIECE`. Cannot change once any EventDish references the dish. |
| `standard_portion_qty` | DECIMAL(12,3) | N | Per-person portion in `default_unit`, non-negative. |
| `description` | VARCHAR(500) | N | Free text. |
| `active` | BOOLEAN | Y | `false` means archived. |
| `created_at` | TIMESTAMPTZ | Y | Creation time. |
| `updated_at` | TIMESTAMPTZ | Y | Last change (Section 15.5). |

### 5.2 `events`

| Column | Type | Req | Meaning and rule |
| :--- | :--- | :---: | :--- |
| `id` | BIGINT | Y | Primary key. |
| `organization_id` | BIGINT | Y | Owning tenant. |
| `created_by_user_id` | BIGINT | N | Creator; same organization (service check). |
| `feedback_prediction_id` | BIGINT | N | Locked prediction lineage; must belong to this event. |
| `name` | VARCHAR(160) | Y | Event name. |
| `event_date` | DATE | Y | Local date of the meal. |
| `event_type` | VARCHAR(32) | Y | For example `BANQUET`. |
| `meal_type` | VARCHAR(24) | Y | For example `DINNER`. |
| `serving_style` | VARCHAR(24) | Y | Default `BUFFET`. |
| `is_festival_or_holiday` | BOOLEAN | Y | Pre-event flag. |
| `expected_guest_count` | INTEGER | Y | Greater than 0. |
| `actual_guest_count` | INTEGER | N | NULL = not reported; 0 = nobody attended. |
| `status` | VARCHAR(20) | Y | `PLANNED`, `PREDICTED`, `COMPLETED`, `CANCELLED`. |
| `notes` | VARCHAR(1000) | N | Planning notes. |
| `planned_menu_snapshot_json` | JSONB | Y | Pre-event menu; frozen when feedback starts. |
| `planned_snapshot_captured_at` | TIMESTAMPTZ | Y | Server time of the last change to the planned snapshot's content. |
| `actual_menu_snapshot_json` | JSONB | N | Holds other-category counts during partial feedback; full snapshot at completion; updated by corrections. |
| `feedback_revision` | INTEGER | Y | 0 = no feedback; +1 per accepted change. |
| `feedback_revision_history_json` | JSONB | Y | Array of `{revision, revisedAt, revisedByUserId, changes}`. |
| `feedback_submitted_at` | TIMESTAMPTZ | N | Time of the latest accepted feedback revision. |
| `feedback_notes` | VARCHAR(1000) | N | Post-event notes. |
| `created_at` | TIMESTAMPTZ | Y | Creation time. |
| `updated_at` | TIMESTAMPTZ | Y | Last change. |

### 5.3 `event_dishes`

| Column | Type | Req | Meaning and rule |
| :--- | :--- | :---: | :--- |
| `id` | BIGINT | Y | Primary key. |
| `organization_id` | BIGINT | Y | Must equal both the event's and the dish's organization. |
| `event_id` | BIGINT | Y | Parent event. |
| `dish_id` | BIGINT | Y | Main-course dish; once per event. |
| `unit` | VARCHAR(16) | Y | Unit of every quantity on this row; equals the dish's `default_unit`. |
| `planned_portion_qty` | DECIMAL(12,3) | N | Planned per-person portion. |
| `notes` | VARCHAR(500) | N | Planning notes. |
| `unplanned` | BOOLEAN | Y | Declared as served without being planned; excluded from forecasts. |
| `added_after_prediction` | BOOLEAN | Y | Server-derived; defined in Section 9.3. |
| `serving_status` | VARCHAR(20) | Y | `PLANNED`, `SERVED`, `REMOVED`, `NEVER_SERVED`. |
| `prepared_quantity` | DECIMAL(12,3) | N | NULL = not reported. |
| `actual_consumed_quantity` | DECIMAL(12,3) | N | Only for `SERVED`. |
| `leftover_quantity` | DECIMAL(12,3) | N | NULL = not reported. |
| `outcome_notes` | VARCHAR(500) | N | Post-event notes. |
| `created_at` | TIMESTAMPTZ | Y | Creation time. |
| `updated_at` | TIMESTAMPTZ | Y | Last change. |

### 5.4 `predictions`

| Column | Type | Req | Meaning and rule |
| :--- | :--- | :---: | :--- |
| `id` | BIGINT | Y | Primary key. |
| `organization_id` | BIGINT | Y | Matches the event. |
| `event_id` | BIGINT | Y | Parent event. |
| `requested_by_user_id` | BIGINT | N | Requester. |
| `version` | INTEGER | Y | 1-based, unique per event; failed runs consume a number. |
| `is_latest` | BOOLEAN | Y | True for at most one `SUCCESS` run per event. |
| `status` | VARCHAR(20) | Y | `SUCCESS` or `FAILED`. |
| `prediction_basis` | VARCHAR(32) | Y | `HISTORY_BASED` (all dishes have history), `PARTIAL_HISTORY`, `COLD_START` (none) **[ASSUMPTION: values not listed in v1.2]**. |
| `historical_records_used` | INTEGER | Y | Rows sent to Gemini. |
| `expected_guest_count_snapshot` | INTEGER | Y | Guest count used. |
| `planned_menu_snapshot_json` | JSONB | Y | Menu and event features used (Section 8.2). |
| `model_name` | VARCHAR(80) | Y | Configured Gemini model. |
| `prompt_version` | VARCHAR(24) | Y | Default `v1.3`. |
| `overall_confidence` | VARCHAR(16) | N | `LOW`, `MEDIUM`, `HIGH` **[ASSUMPTION]**. |
| `failure_reason` | VARCHAR(500) | N | Required when `FAILED`; sanitized. |
| `generated_at` | TIMESTAMPTZ | Y | When the run produced its result. |
| `created_at` | TIMESTAMPTZ | Y | Row creation. |
| `updated_at` | TIMESTAMPTZ | Y | Last change. |

### 5.5 `prediction_items`

| Column | Type | Req | Meaning and rule |
| :--- | :--- | :---: | :--- |
| `id` | BIGINT | Y | Primary key. |
| `organization_id` | BIGINT | Y | Matches prediction and EventDish. |
| `event_id` | BIGINT | Y | Matches prediction and EventDish. |
| `prediction_id` | BIGINT | Y | Parent run. |
| `event_dish_id` | BIGINT | Y | Menu line forecast. |
| `dish_id` | BIGINT | Y | Must be that menu line's dish. |
| `estimated_consumption` | DECIMAL(12,3) | Y | Non-negative, in `unit`. |
| `unit` | VARCHAR(16) | Y | Same as the menu line's unit. |
| `confidence` | VARCHAR(16) | Y | `LOW`, `MEDIUM`, `HIGH`. |
| `reasoning` | VARCHAR(1000) | N | Short model explanation. |
| `assumptions_json` | JSONB | Y | Array of strings. |
| `created_at` | TIMESTAMPTZ | Y | Creation time. |
| `updated_at` | TIMESTAMPTZ | Y | Equals creation time in normal flow. |

### 5.6 `historical_consumption_records`

| Column | Type | Req | Class | Meaning and rule |
| :--- | :--- | :---: | :--- | :--- |
| `id` | BIGINT | Y | Key | Primary key. |
| `organization_id` | BIGINT | Y | Key | Tenant. |
| `event_id` | BIGINT | Y | Key | Source event. |
| `dish_id` | BIGINT | Y | Key | Dish. |
| `event_dish_id` | BIGINT | Y | Key | Source menu line. |
| `prediction_id` | BIGINT | N | Lineage | Equals the event's locked prediction. |
| `prediction_item_id` | BIGINT | N | Lineage | Item for this dish. |
| `prediction_version` | INTEGER | N | Lineage | Version of that prediction. |
| `feature_source` | VARCHAR(24) | Y | Audit | `PREDICTION_SNAPSHOT` or `EVENT_AT_FEEDBACK`. |
| `features_captured_at` | TIMESTAMPTZ | Y | Audit | When the source snapshot was recorded. |
| `features_cutoff_at` | TIMESTAMPTZ | Y | Audit | Start of `event_date` in the application time zone. |
| `features_verified_pre_event` | BOOLEAN | Y | Audit | Default `FALSE`; Section 10.3. |
| `event_date` | DATE | Y | Pre | Event date. |
| `day_of_week` | SMALLINT | Y | Pre | ISO 1 (Monday) to 7. |
| `month_of_year` | SMALLINT | Y | Pre | 1 to 12. |
| `event_type` | VARCHAR(32) | Y | Pre | From the feature source. |
| `meal_type` | VARCHAR(24) | Y | Pre | From the feature source. |
| `serving_style` | VARCHAR(24) | Y | Pre | From the feature source. |
| `is_festival_or_holiday` | BOOLEAN | Y | Pre | From the feature source. |
| `dish_category` | VARCHAR(24) | Y | Pre | `MAIN_COURSE`. |
| `food_type` | VARCHAR(16) | Y | Pre | From the snapshot entry. |
| `taste_tags_json` | JSONB | Y | Pre | From the snapshot entry. |
| `canonical_unit` | VARCHAR(16) | Y | Pre | Equals the EventDish unit; all quantities below use it. |
| `expected_guest_count` | INTEGER | Y | Pre | From the feature source. |
| `actual_guest_count` | INTEGER | Y | Post | Rows are created only once it is known. |
| `guest_count_variance` | INTEGER | Y | Post | Actual minus expected. |
| `planned_menu_snapshot_json` | JSONB | Y | Pre | From the feature source. |
| `actual_menu_snapshot_json` | JSONB | N | Post | NULL until the event completes. |
| `added_after_prediction` | BOOLEAN | Y | Post | Copied from EventDish. |
| `serving_status` | VARCHAR(20) | Y | Post | `SERVED`, `REMOVED`, `NEVER_SERVED`. |
| `predicted_consumption_qty` | DECIMAL(12,3) | N | Forecast | From the lineage item. |
| `prepared_quantity` | DECIMAL(12,3) | N | Post | NULL = unknown. |
| `actual_consumed_quantity` | DECIMAL(12,3) | N | Target | 0 is a real observation. |
| `leftover_quantity` | DECIMAL(12,3) | N | Post | NULL = unknown. |
| `signed_prediction_error` | DECIMAL(12,3) | N | Derived | Section 14. |
| `absolute_error` | DECIMAL(12,3) | N | Derived | Section 14. |
| `absolute_percentage_error` | DECIMAL(20,4) | N | Derived | Percent; NULL when actual is 0. |
| `actual_consumed_per_guest` | DECIMAL(12,6) | N | Derived | NULL when guests are 0. |
| `waste_ratio` | DECIMAL(20,4) | N | Derived | Leftover / prepared. |
| `unaccounted_quantity` | DECIMAL(12,3) | N | Derived | May be negative. |
| `data_quality_flags_json` | JSONB | Y | Audit | Array of warning codes. |
| `is_ml_eligible` | BOOLEAN | Y | Audit | Default `FALSE`; Section 11. |
| `feedback_revision` | INTEGER | Y | Audit | Event revision that last changed this row. |
| `feedback_revision_history_json` | JSONB | Y | Audit | Row-level changes. |
| `feedback_submitted_at` | TIMESTAMPTZ | Y | Audit | When this row's current values were submitted. |
| `created_at` | TIMESTAMPTZ | Y | Audit | Creation time. |
| `updated_at` | TIMESTAMPTZ | Y | Audit | Last change. |

---

## 6. Complete DDL (PostgreSQL)

Prerequisite: `organizations(id BIGINT PRIMARY KEY)` and `users(id BIGINT PRIMARY KEY)` exist **[VERIFY]**. If either uses `UUID`, change every referencing column.

This is a fresh schema, not a migration. If v1.2 or v1.3 tables already hold data, write a separate migration that backfills the new columns and repairs inconsistent rows before adding constraints. Capture times that were never recorded cannot be reconstructed: set `features_verified_pre_event = FALSE` and `is_ml_eligible = FALSE` for those rows.

```sql
-- =====================================================================
-- 1. DISHES (Main-Course catalog only)
-- =====================================================================
CREATE TABLE dishes (
    id                   BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    organization_id      BIGINT         NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    name                 VARCHAR(120)   NOT NULL,
    normalized_name      VARCHAR(120)   NOT NULL,
    category             VARCHAR(24)    NOT NULL DEFAULT 'MAIN_COURSE',
    food_type            VARCHAR(16)    NOT NULL,
    taste_tags_json      JSONB          NOT NULL DEFAULT '[]'::jsonb,
    default_unit         VARCHAR(16)    NOT NULL,
    standard_portion_qty DECIMAL(12,3),
    description          VARCHAR(500),
    active               BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_dishes_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_dishes_org_id_unit UNIQUE (organization_id, id, default_unit),
    CONSTRAINT uq_dishes_org_norm_name UNIQUE (organization_id, normalized_name),
    CONSTRAINT chk_dishes_main_course_only CHECK (category = 'MAIN_COURSE'),
    CONSTRAINT chk_dishes_unit CHECK (default_unit IN ('KG', 'L', 'PIECE')),
    CONSTRAINT chk_dishes_portion_nonneg CHECK (standard_portion_qty IS NULL OR standard_portion_qty >= 0)
);
CREATE INDEX idx_dishes_org_active ON dishes (organization_id, active);

-- =====================================================================
-- 2. EVENTS  (feedback FK is added after predictions exists)
-- =====================================================================
CREATE TABLE events (
    id                             BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    organization_id                BIGINT         NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    created_by_user_id             BIGINT         REFERENCES users(id) ON DELETE RESTRICT,
    feedback_prediction_id         BIGINT,
    name                           VARCHAR(160)   NOT NULL,
    event_date                     DATE           NOT NULL,
    event_type                     VARCHAR(32)    NOT NULL,
    meal_type                      VARCHAR(24)    NOT NULL,
    serving_style                  VARCHAR(24)    NOT NULL DEFAULT 'BUFFET',
    is_festival_or_holiday         BOOLEAN        NOT NULL DEFAULT FALSE,
    expected_guest_count           INTEGER        NOT NULL,
    actual_guest_count             INTEGER,
    status                         VARCHAR(20)    NOT NULL DEFAULT 'PLANNED',
    notes                          VARCHAR(1000),
    planned_menu_snapshot_json     JSONB          NOT NULL,
    planned_snapshot_captured_at   TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    actual_menu_snapshot_json      JSONB,
    feedback_revision              INTEGER        NOT NULL DEFAULT 0,
    feedback_revision_history_json JSONB          NOT NULL DEFAULT '[]'::jsonb,
    feedback_submitted_at          TIMESTAMPTZ,
    feedback_notes                 VARCHAR(1000),
    created_at                     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at                     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_events_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_events_org_id_feedback_pred UNIQUE (organization_id, id, feedback_prediction_id),
    CONSTRAINT chk_events_status CHECK (status IN ('PLANNED', 'PREDICTED', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT chk_events_expected_guests CHECK (expected_guest_count > 0),
    CONSTRAINT chk_events_actual_guests CHECK (actual_guest_count IS NULL OR actual_guest_count >= 0),
    CONSTRAINT chk_events_feedback_rev CHECK (feedback_revision >= 0),
    CONSTRAINT chk_events_feedback_time CHECK ((feedback_revision = 0) = (feedback_submitted_at IS NULL)),
    CONSTRAINT chk_events_feedback_pred CHECK (feedback_prediction_id IS NULL OR feedback_revision > 0),
    CONSTRAINT chk_events_completed CHECK (
        status <> 'COMPLETED'
        OR (actual_guest_count IS NOT NULL AND actual_menu_snapshot_json IS NOT NULL AND feedback_revision > 0)
    ),
    CONSTRAINT chk_events_cancelled CHECK (status <> 'CANCELLED' OR feedback_revision = 0)
);
CREATE INDEX idx_events_org_status_date ON events (organization_id, status, event_date DESC);

-- Once feedback exists, the lineage choice (a prediction ID or NULL) is permanent.
CREATE FUNCTION enforce_event_lineage_lock() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.feedback_revision > 0
       AND (NEW.feedback_prediction_id IS DISTINCT FROM OLD.feedback_prediction_id
            OR NEW.feedback_revision < OLD.feedback_revision) THEN
        RAISE EXCEPTION 'trg_events_lineage_lock: feedback lineage is locked for event %', OLD.id
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_events_lineage_lock BEFORE UPDATE ON events
    FOR EACH ROW EXECUTE FUNCTION enforce_event_lineage_lock();

-- =====================================================================
-- 3. EVENT_DISHES
-- =====================================================================
CREATE TABLE event_dishes (
    id                       BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    organization_id          BIGINT         NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    event_id                 BIGINT         NOT NULL,
    dish_id                  BIGINT         NOT NULL,
    unit                     VARCHAR(16)    NOT NULL,
    planned_portion_qty      DECIMAL(12,3),
    notes                    VARCHAR(500),
    unplanned                BOOLEAN        NOT NULL DEFAULT FALSE,
    added_after_prediction   BOOLEAN        NOT NULL DEFAULT FALSE,
    serving_status           VARCHAR(20)    NOT NULL DEFAULT 'PLANNED',
    prepared_quantity        DECIMAL(12,3),
    actual_consumed_quantity DECIMAL(12,3),
    leftover_quantity        DECIMAL(12,3),
    outcome_notes            VARCHAR(500),
    created_at               TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at               TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_event_dishes_event_dish UNIQUE (event_id, dish_id),
    CONSTRAINT uq_event_dishes_lineage UNIQUE (organization_id, event_id, id, dish_id, unit),
    CONSTRAINT fk_ed_event_org FOREIGN KEY (organization_id, event_id)
        REFERENCES events (organization_id, id) ON DELETE RESTRICT,
    -- unit must equal the dish's default unit; this also freezes default_unit once referenced
    CONSTRAINT fk_ed_dish_org_unit FOREIGN KEY (organization_id, dish_id, unit)
        REFERENCES dishes (organization_id, id, default_unit) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_ed_unplanned_flag CHECK (
        unplanned = FALSE OR added_after_prediction = TRUE OR serving_status = 'REMOVED'
    ),
    CONSTRAINT chk_ed_unit CHECK (unit IN ('KG', 'L', 'PIECE')),
    CONSTRAINT chk_ed_serving_status CHECK (serving_status IN ('PLANNED', 'SERVED', 'REMOVED', 'NEVER_SERVED')),
    CONSTRAINT chk_ed_planned_portion CHECK (planned_portion_qty IS NULL OR planned_portion_qty >= 0),
    CONSTRAINT chk_ed_prepared CHECK (prepared_quantity IS NULL OR prepared_quantity >= 0),
    CONSTRAINT chk_ed_consumed CHECK (actual_consumed_quantity IS NULL OR actual_consumed_quantity >= 0),
    CONSTRAINT chk_ed_leftover CHECK (leftover_quantity IS NULL OR leftover_quantity >= 0),
    CONSTRAINT chk_ed_planned_no_outcome CHECK (
        serving_status <> 'PLANNED'
        OR (prepared_quantity IS NULL AND actual_consumed_quantity IS NULL AND leftover_quantity IS NULL)
    ),
    CONSTRAINT chk_ed_consumed_only_served CHECK (serving_status = 'SERVED' OR actual_consumed_quantity IS NULL),
    CONSTRAINT chk_ed_removed_no_qty CHECK (
        serving_status <> 'REMOVED' OR (prepared_quantity IS NULL AND leftover_quantity IS NULL)
    )
);
CREATE INDEX idx_event_dishes_dish_event ON event_dishes (dish_id, event_id);

-- =====================================================================
-- 4. PREDICTIONS
-- =====================================================================
CREATE TABLE predictions (
    id                            BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    organization_id               BIGINT       NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    event_id                      BIGINT       NOT NULL,
    requested_by_user_id          BIGINT       REFERENCES users(id) ON DELETE RESTRICT,
    version                       INTEGER      NOT NULL,
    is_latest                     BOOLEAN      NOT NULL DEFAULT FALSE,
    status                        VARCHAR(20)  NOT NULL,
    prediction_basis              VARCHAR(32)  NOT NULL,
    historical_records_used       INTEGER      NOT NULL DEFAULT 0,
    expected_guest_count_snapshot INTEGER      NOT NULL,
    planned_menu_snapshot_json    JSONB        NOT NULL,
    model_name                    VARCHAR(80)  NOT NULL,
    prompt_version                VARCHAR(24)  NOT NULL DEFAULT 'v1.3',
    overall_confidence            VARCHAR(16),
    failure_reason                VARCHAR(500),
    generated_at                  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_at                    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_predictions_event_version UNIQUE (event_id, version),
    CONSTRAINT uq_predictions_org_event_id UNIQUE (organization_id, event_id, id),
    CONSTRAINT uq_predictions_lineage UNIQUE (organization_id, event_id, id, version),
    CONSTRAINT fk_predictions_event_org FOREIGN KEY (organization_id, event_id)
        REFERENCES events (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_predictions_version CHECK (version >= 1),
    CONSTRAINT chk_predictions_status CHECK (status IN ('SUCCESS', 'FAILED')),
    CONSTRAINT chk_predictions_latest_success CHECK (is_latest = FALSE OR status = 'SUCCESS'),
    CONSTRAINT chk_predictions_failure CHECK (status <> 'FAILED' OR failure_reason IS NOT NULL),
    CONSTRAINT chk_predictions_basis CHECK (
        prediction_basis IN ('HISTORY_BASED', 'PARTIAL_HISTORY', 'COLD_START')
    ),
    CONSTRAINT chk_predictions_records_used CHECK (historical_records_used >= 0),
    CONSTRAINT chk_predictions_guests CHECK (expected_guest_count_snapshot > 0),
    CONSTRAINT chk_predictions_confidence CHECK (
        overall_confidence IS NULL OR overall_confidence IN ('LOW', 'MEDIUM', 'HIGH')
    )
);
-- At most one latest prediction per event.
CREATE UNIQUE INDEX uq_predictions_one_latest ON predictions (event_id) WHERE is_latest = TRUE;
CREATE INDEX idx_predictions_org_event_latest ON predictions (organization_id, event_id, is_latest);

-- Feedback prediction must belong to the same organization AND the same event.
-- With MATCH SIMPLE (default), a NULL feedback_prediction_id is not checked.
ALTER TABLE events
    ADD CONSTRAINT fk_events_feedback_prediction
    FOREIGN KEY (organization_id, id, feedback_prediction_id)
    REFERENCES predictions (organization_id, event_id, id) ON DELETE RESTRICT;

-- =====================================================================
-- 5. PREDICTION_ITEMS
-- =====================================================================
CREATE TABLE prediction_items (
    id                    BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    organization_id       BIGINT         NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    event_id              BIGINT         NOT NULL,
    prediction_id         BIGINT         NOT NULL,
    event_dish_id         BIGINT         NOT NULL,
    dish_id               BIGINT         NOT NULL,
    estimated_consumption DECIMAL(12,3)  NOT NULL,
    unit                  VARCHAR(16)    NOT NULL,
    confidence            VARCHAR(16)    NOT NULL,
    reasoning             VARCHAR(1000),
    assumptions_json      JSONB          NOT NULL DEFAULT '[]'::jsonb,
    created_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_pred_items_pred_dish UNIQUE (prediction_id, dish_id),
    CONSTRAINT uq_pred_items_lineage
        UNIQUE (organization_id, event_id, prediction_id, id, event_dish_id, dish_id),
    CONSTRAINT fk_pred_items_prediction FOREIGN KEY (organization_id, event_id, prediction_id)
        REFERENCES predictions (organization_id, event_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_pred_items_event_dish FOREIGN KEY (organization_id, event_id, event_dish_id, dish_id, unit)
        REFERENCES event_dishes (organization_id, event_id, id, dish_id, unit)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_pred_items_est CHECK (estimated_consumption >= 0),
    CONSTRAINT chk_pred_items_unit CHECK (unit IN ('KG', 'L', 'PIECE')),
    CONSTRAINT chk_pred_items_confidence CHECK (confidence IN ('LOW', 'MEDIUM', 'HIGH'))
);
CREATE INDEX idx_pred_items_event_dish ON prediction_items (event_dish_id);

-- =====================================================================
-- 6. HISTORICAL_CONSUMPTION_RECORDS
-- =====================================================================
CREATE TABLE historical_consumption_records (
    id                             BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    organization_id                BIGINT         NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    event_id                       BIGINT         NOT NULL,
    dish_id                        BIGINT         NOT NULL,
    event_dish_id                  BIGINT         NOT NULL,
    prediction_id                  BIGINT,
    prediction_item_id             BIGINT,
    prediction_version             INTEGER,
    feature_source                 VARCHAR(24)    NOT NULL,
    features_captured_at           TIMESTAMPTZ    NOT NULL,
    features_cutoff_at             TIMESTAMPTZ    NOT NULL,
    features_verified_pre_event    BOOLEAN        NOT NULL DEFAULT FALSE,
    event_date                     DATE           NOT NULL,
    day_of_week                    SMALLINT       NOT NULL,
    month_of_year                  SMALLINT       NOT NULL,
    event_type                     VARCHAR(32)    NOT NULL,
    meal_type                      VARCHAR(24)    NOT NULL,
    serving_style                  VARCHAR(24)    NOT NULL,
    is_festival_or_holiday         BOOLEAN        NOT NULL DEFAULT FALSE,
    dish_category                  VARCHAR(24)    NOT NULL DEFAULT 'MAIN_COURSE',
    food_type                      VARCHAR(16)    NOT NULL,
    taste_tags_json                JSONB          NOT NULL DEFAULT '[]'::jsonb,
    canonical_unit                 VARCHAR(16)    NOT NULL,
    expected_guest_count           INTEGER        NOT NULL,
    actual_guest_count             INTEGER        NOT NULL,
    guest_count_variance           INTEGER        NOT NULL,
    planned_menu_snapshot_json     JSONB          NOT NULL,
    actual_menu_snapshot_json      JSONB,
    added_after_prediction         BOOLEAN        NOT NULL DEFAULT FALSE,
    serving_status                 VARCHAR(20)    NOT NULL,
    predicted_consumption_qty      DECIMAL(12,3),
    prepared_quantity              DECIMAL(12,3),
    actual_consumed_quantity       DECIMAL(12,3),
    leftover_quantity              DECIMAL(12,3),
    signed_prediction_error        DECIMAL(12,3),
    absolute_error                 DECIMAL(12,3),
    absolute_percentage_error      DECIMAL(20,4),
    actual_consumed_per_guest      DECIMAL(12,6),
    waste_ratio                    DECIMAL(20,4),
    unaccounted_quantity           DECIMAL(12,3),
    data_quality_flags_json        JSONB          NOT NULL DEFAULT '[]'::jsonb,
    is_ml_eligible                 BOOLEAN        NOT NULL DEFAULT FALSE,
    feedback_revision              INTEGER        NOT NULL DEFAULT 1,
    feedback_revision_history_json JSONB          NOT NULL DEFAULT '[]'::jsonb,
    feedback_submitted_at          TIMESTAMPTZ    NOT NULL,
    created_at                     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at                     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_hcr_event_dish UNIQUE (event_id, dish_id),

    -- Tenant, event, dish and menu-line consistency
    CONSTRAINT fk_hcr_event_org FOREIGN KEY (organization_id, event_id)
        REFERENCES events (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_hcr_dish_org FOREIGN KEY (organization_id, dish_id)
        REFERENCES dishes (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_hcr_event_dish FOREIGN KEY (organization_id, event_id, event_dish_id, dish_id, canonical_unit)
        REFERENCES event_dishes (organization_id, event_id, id, dish_id, unit)
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    -- Lineage consistency (skipped by the database only when lineage is NULL)
    CONSTRAINT fk_hcr_prediction_version
        FOREIGN KEY (organization_id, event_id, prediction_id, prediction_version)
        REFERENCES predictions (organization_id, event_id, id, version) ON DELETE RESTRICT,
    CONSTRAINT fk_hcr_prediction_item
        FOREIGN KEY (organization_id, event_id, prediction_id, prediction_item_id, event_dish_id, dish_id)
        REFERENCES prediction_items
            (organization_id, event_id, prediction_id, id, event_dish_id, dish_id) ON DELETE RESTRICT,
    CONSTRAINT fk_hcr_locked_prediction FOREIGN KEY (organization_id, event_id, prediction_id)
        REFERENCES events (organization_id, id, feedback_prediction_id) ON DELETE RESTRICT,
    CONSTRAINT chk_hcr_lineage_all_or_none CHECK (
        (prediction_id IS NULL AND prediction_item_id IS NULL AND prediction_version IS NULL)
        OR (prediction_id IS NOT NULL AND prediction_item_id IS NOT NULL AND prediction_version IS NOT NULL)
    ),
    CONSTRAINT chk_hcr_forecast_needs_lineage CHECK (
        (prediction_id IS NULL) = (predicted_consumption_qty IS NULL)
    ),
    CONSTRAINT chk_hcr_feature_source CHECK (
        feature_source IN ('PREDICTION_SNAPSHOT', 'EVENT_AT_FEEDBACK')
        AND (prediction_id IS NULL OR feature_source = 'PREDICTION_SNAPSHOT')
    ),
    CONSTRAINT chk_hcr_added_no_lineage CHECK (added_after_prediction = FALSE OR prediction_id IS NULL),

    CONSTRAINT chk_hcr_features_verified CHECK (
        features_verified_pre_event = FALSE OR features_captured_at < features_cutoff_at
    ),

    -- Domain checks
    CONSTRAINT chk_hcr_main_course_only CHECK (dish_category = 'MAIN_COURSE'),
    CONSTRAINT chk_hcr_unit CHECK (canonical_unit IN ('KG', 'L', 'PIECE')),
    CONSTRAINT chk_hcr_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT chk_hcr_month CHECK (month_of_year BETWEEN 1 AND 12),
    CONSTRAINT chk_hcr_expected_guests CHECK (expected_guest_count > 0),
    CONSTRAINT chk_hcr_actual_guests CHECK (actual_guest_count >= 0),
    CONSTRAINT chk_hcr_variance CHECK (guest_count_variance = actual_guest_count - expected_guest_count),
    CONSTRAINT chk_hcr_serving_status CHECK (serving_status IN ('SERVED', 'REMOVED', 'NEVER_SERVED')),
    CONSTRAINT chk_hcr_predicted CHECK (predicted_consumption_qty IS NULL OR predicted_consumption_qty >= 0),
    CONSTRAINT chk_hcr_consumed CHECK (actual_consumed_quantity IS NULL OR actual_consumed_quantity >= 0),
    CONSTRAINT chk_hcr_prepared CHECK (prepared_quantity IS NULL OR prepared_quantity >= 0),
    CONSTRAINT chk_hcr_leftover CHECK (leftover_quantity IS NULL OR leftover_quantity >= 0),
    CONSTRAINT chk_hcr_consumed_only_served CHECK (serving_status = 'SERVED' OR actual_consumed_quantity IS NULL),
    CONSTRAINT chk_hcr_removed_no_qty CHECK (
        serving_status <> 'REMOVED' OR (prepared_quantity IS NULL AND leftover_quantity IS NULL)
    ),
    CONSTRAINT chk_hcr_abs_error CHECK (absolute_error IS NULL OR absolute_error >= 0),
    CONSTRAINT chk_hcr_ape CHECK (absolute_percentage_error IS NULL OR absolute_percentage_error >= 0),
    CONSTRAINT chk_hcr_per_guest CHECK (actual_consumed_per_guest IS NULL OR actual_consumed_per_guest >= 0),
    CONSTRAINT chk_hcr_waste CHECK (waste_ratio IS NULL OR waste_ratio >= 0),
    CONSTRAINT chk_hcr_revision CHECK (feedback_revision >= 1),
    CONSTRAINT chk_hcr_ml_eligible CHECK (
        is_ml_eligible = FALSE
        OR (serving_status = 'SERVED'
            AND added_after_prediction = FALSE
            AND features_verified_pre_event = TRUE
            AND actual_consumed_quantity IS NOT NULL
            AND actual_guest_count > 0
            AND actual_menu_snapshot_json IS NOT NULL)
    )
);
CREATE INDEX idx_hcr_org_dish_date
    ON historical_consumption_records (organization_id, dish_id, event_date DESC);
CREATE INDEX idx_hcr_org_ml_eligible_date
    ON historical_consumption_records (organization_id, is_ml_eligible, dish_id, event_date DESC);
CREATE INDEX idx_hcr_org_context
    ON historical_consumption_records (organization_id, event_type, meal_type, event_date DESC);
CREATE INDEX idx_hcr_prediction ON historical_consumption_records (prediction_id);
```

### What the database enforces and what the service must enforce

| Database | Service only |
| :--- | :--- |
| Same organization and event across all six tables. | Actor `User` belongs to the organization (auth schema is unchanged). |
| Feedback prediction belongs to its event. | Feedback prediction has `status = SUCCESS`. |
| Populated HCR lineage matches version, item, menu line and locked prediction. | The lock never changes after first feedback, including a "no prediction" lock. |
| Lineage all-or-none. | Lineage is populated whenever the locked prediction has an item for the dish. |
| At most one latest, successful prediction. | The newest successful run is the latest one. |
| Quantity and serving-status contradictions. | Unit conversion, derived metrics, status transitions, snapshot JSON shape, ML eligibility's "event completed" rule. |
| One unit across Dish, EventDish, PredictionItem and HCR. | Conversion of input quantities before storage. |
| Lineage choice and revision number cannot change or reset after first feedback. | Choosing the lineage correctly at first feedback. |
| Verified features require capture before the stored cutoff. | Truthful capture time and cutoff; feature-snapshot membership. |

---

## 7. Multi-Tenancy and Data Isolation

1. `TenantContextService` derives `organizationId` and `userId` from the authenticated principal. Request DTOs have no `organizationId`; configure Jackson to reject it (`400`) or ignore it consistently.
2. Every repository method takes `organizationId`, for example `findByIdAndOrganizationId`. Never expose an unscoped `findById` to services.
3. Composite FKs (Section 6) reject cross-tenant links even if a service check is missed.
4. A resource in another organization returns `404`, the same as a missing one.
5. Gemini requests contain only the current organization's rows. Do not send user identities or free-text feedback notes.
6. Treat dish names and notes sent to Gemini as data. Delimit them in the prompt and validate output strictly.

---

## 8. Prediction Workflow

### 8.1 Preconditions
* Event belongs to the organization, `status` is `PLANNED` or `PREDICTED`, and `feedback_revision = 0`.
* At least one **planned line**: `unplanned = false` and `serving_status <> 'REMOVED'`. Only planned lines are sent, including ones attached after an earlier run.
* **[ASSUMPTION]** Generation is also rejected when `event_date` is before today, because a later run could not count as a genuine forecast.

### 8.2 Steps
1. **Read transaction:** load event and menu. Build the feature snapshot and compute its SHA-256 fingerprint.
2. Retrieve history per dish (Section 10) with `asOf = now`.
3. Compute per dish: sample count, and mean, median, min and max of `actual_consumed_per_guest`.
4. Commit. **No transaction or lock is held during the Gemini call.**
5. Call Gemini and validate the response (8.3).
6. **Write transaction** (Section 15): lock the event, recheck preconditions and fingerprint, retire the previous latest run, insert the Prediction and items, set `status = PREDICTED`.
7. On Gemini failure or invalid output, store a `FAILED` run (`is_latest = false`, no items) in its own locked transaction and return `502`. The previous latest run and event status do not change.

Feature snapshot (`planned_menu_snapshot_json`):

```json
{
  "schemaVersion": 1,
  "event": {"eventDate": "2026-12-20", "eventType": "BANQUET", "mealType": "DINNER",
            "servingStyle": "BUFFET", "isFestivalOrHoliday": false, "expectedGuestCount": 200},
  "mainCourseDishes": [
    {"eventDishId": 501, "dishId": 101, "name": "Paneer Butter Masala", "foodType": "VEG",
     "tasteTags": ["SAVORY", "SPICY"], "unit": "KG", "plannedPortionQty": 0.220},
    {"eventDishId": 502, "dishId": 102, "name": "Dal Makhani", "foodType": "VEG",
     "tasteTags": ["SAVORY"], "unit": "KG", "plannedPortionQty": 0.160}
  ],
  "otherCategoryCounts": {"starterCount": 3, "dessertCount": 2, "beverageCount": 2,
                          "saladCount": 1, "accompanimentCount": 1, "otherCount": 0}
}
```

`events.planned_menu_snapshot_json` uses the same shape and lists exactly the planned lines. Rules:
* It is updated only by event and menu writes made while `feedback_revision = 0`.
* Entries for unchanged lines are copied, not re-read from `dishes`, so renaming a dish does not alter the snapshot.
* `planned_snapshot_captured_at` is set to the server clock only when the parsed JSON content actually changes.

A prediction's own snapshot lists exactly the lines sent to Gemini.

The actual snapshot has `mainCourseDishes` entries with `eventDishId`, `dishId`, `servingStatus`, `addedAfterPrediction`, plus `otherCategoryCounts`.

### 8.3 Gemini response contract

```json
{
  "overallConfidence": "MEDIUM",
  "items": [
    {"eventDishId": 501, "dishId": 101, "estimatedConsumption": 45.0, "unit": "KG",
     "confidence": "MEDIUM", "reasoning": "Close to past banquet dinners per guest.",
     "assumptions": ["Attendance near 200"]},
    {"eventDishId": 502, "dishId": 102, "estimatedConsumption": 30.0, "unit": "KG",
     "confidence": "MEDIUM", "reasoning": "Based on median consumption per guest.",
     "assumptions": []}
  ]
}
```

Reject the response unless every planned `eventDishId` appears exactly once with its matching `dishId`, no extra items exist, quantities are finite and non-negative, units equal the menu line's unit, enums are valid and strings fit their columns. With no history, the prompt uses `plannedPortionQty` or the dish's `standard_portion_qty` as context.

---

### 8.4 Removing a dish from an event
`DELETE /api/events/{id}/dishes/{eventDishId}`, under the event lock, while `feedback_revision = 0` and the event is `PLANNED` or `PREDICTED`:

| Line | Action | Result |
| :--- | :--- | :--- |
| No PredictionItem references it | Hard delete. | `DELETED` |
| Referenced by any PredictionItem | Keep the row; set `serving_status = REMOVED`. | `MARKED_REMOVED` |
| Already `REMOVED` | Nothing changes. | `MARKED_REMOVED` |

In every case:
* The planned snapshot is updated. Predictions, items and their snapshots are never edited or deleted.
* Event status is unchanged. The latest prediction is returned with `"stale": true` when its line set, guest count or event features differ from the current planned snapshot. `stale` is computed, not stored.
* A prediction in flight fails its fingerprint check with `INPUT_CHANGED`.

Attaching the same dish again reactivates the `REMOVED` row (same `eventDishId`, status `PLANNED`, new planned values). A line referenced by any PredictionItem always has `unplanned = false`: it was forecast, so a reactivation request with `unplanned: true` is stored as `false`. After feedback starts, `DELETE` returns `409`; report removal through `servingStatus: "REMOVED"` in feedback. A hard delete never relies on the database rejecting it, but the `RESTRICT` FKs remain the backstop.

---

## 9. Feedback and Revision Workflow

### 9.1 Lineage lock (first accepted feedback)
* If the event has any `SUCCESS` prediction, `predictionId` is required and must be one of this event's successful runs. It need not be the latest.
* If it has none, `predictionId` must be omitted. HCR lineage stays NULL.
* The first accepted feedback is the change of `feedback_revision` from 0 to 1. It must contain at least one of `actualGuestCount`, `actualOtherCategoryCounts`, `feedbackNotes` or `dishOutcomes`; otherwise `400`.
* The choice, including "no prediction", is permanent. `feedback_revision > 0` with a NULL `feedback_prediction_id` **is** the locked "no prediction" state.

| Locked value | `predictionId` omitted | explicit `null` | same ID | any other ID |
| :--- | :--- | :--- | :--- | :--- |
| Prediction 12 | Accepted | `409 LINEAGE_LOCKED` | Accepted | `409 LINEAGE_LOCKED` |
| None (NULL) | Accepted | Accepted, no change | n/a | `409 LINEAGE_LOCKED` |

The service checks this under the event lock, before applying anything. `trg_events_lineage_lock` is the backstop.
* Never point lineage at a `FAILED` run, and never fabricate it.

### 9.2 Patch semantics across multiple dishes

| In the request | Effect |
| :--- | :--- |
| Dish not listed in `dishOutcomes` | Unchanged. |
| Field omitted | Unchanged. |
| Field explicitly `null` | Cleared (subject to the rules below). |
| Field `0` | Stored as a confirmed zero. |

A dish is **resolved** when it is `REMOVED`, `NEVER_SERVED`, or `SERVED` with a non-null consumed quantity. `PLANNED`, or `SERVED` with NULL consumption, is **unresolved**.

The whole request is atomic: one invalid dish rejects all changes.

### 9.3 `unplanned` and `added_after_prediction`
`unplanned` is what the client declares when attaching a dish: it was served without being planned. The server forces it to `true` for attaches after feedback starts.

`added_after_prediction` keeps its v1.2 name and has one meaning: **this line is not part of the plan that the feedback is measured against.** It is always derived by the server.

| Situation | Value |
| :--- | :--- |
| Before feedback (provisional) | `unplanned`, or a successful prediction existed when the line was attached or reactivated. |
| Feedback locked to prediction P | `true` exactly when P has no item for the line **and** the line is not `REMOVED`. |
| Feedback locked to no prediction | Equal to `unplanned`. |

The locked formulas are applied to all lines at first feedback, and re-applied to any line whose status or existence changes later. Other prediction versions have no effect. Examples with runs v1 and v2:

| Line | Locked to v1 | Locked to v2 |
| :--- | :---: | :---: |
| Planned before v1 | false | false |
| Attached between v1 and v2 | true | false |
| Attached after v2 | true | true |
| In v1, removed before v2 | false | false (`REMOVED`) |

A removed line has no HCR lineage if P has no item for it, and is never ML eligible. If feedback later changes such a line from `REMOVED` to `SERVED`, the formula makes it `true`.

A dish served but never planned is attached with `POST /api/events/{id}/dishes` and `unplanned: true`, then reported in feedback.

### 9.4 State matrix

| State | `serving_status` | Consumed | Prepared / leftover | Resolved | ML eligible possible |
| :--- | :--- | :--- | :--- | :---: | :---: |
| Not reported | `PLANNED` | NULL | NULL | No | No |
| Served, consumption unknown | `SERVED` | NULL | Optional | No | No |
| Served, nothing consumed | `SERVED` | `0` | Optional | Yes | Yes |
| Served, consumed | `SERVED` | `> 0` | Optional | Yes | Yes |
| Taken off the menu before preparation | `REMOVED` | NULL | NULL | Yes | No |
| On the menu but not served (may have been cooked) | `NEVER_SERVED` | NULL | Optional | Yes | No |

**[ASSUMPTION]** The `REMOVED` / `NEVER_SERVED` distinction is defined here; v1.2 named both without separating them.

### 9.5 HCR upsert
HCR rows are written only when `actual_guest_count` is known, for every EventDish whose status is not `PLANNED`.

* Before guest count arrives, outcomes are saved on `event_dishes` only.
* When it first arrives, rows are created for **all** previously reported dishes, not just those in this request.
* The key is `(event_id, dish_id)`. Under the event lock, find then insert or update.
* A change to guest count recalculates every HCR row of the event.
* Once set, `actual_guest_count` cannot be cleared.
* A dish with an HCR row cannot revert to `PLANNED`.

### 9.6 Event completion
The event becomes `COMPLETED` in the same transaction when all of these hold:

1. `actual_guest_count` is not NULL (0 allowed).
2. `actualOtherCategoryCounts` has been supplied **[ASSUMPTION: required to form a complete actual snapshot]**.
3. The event has at least one EventDish, and every one is resolved.

Then write `events.actual_menu_snapshot_json`, copy it to every HCR row and re-evaluate `is_ml_eligible` for all of them. `prepared_quantity` and `leftover_quantity` never block completion.

Until completion, the event keeps `PLANNED` or `PREDICTED`, all its HCR rows have `is_ml_eligible = false`, and the backend stores the supplied other-category counts in `actual_menu_snapshot_json`.

After completion, corrections are allowed, but one that would leave a dish unresolved returns `400`.

### 9.7 Revisions
* The client sends `expectedFeedbackRevision`; a mismatch returns `409`.
* A request that changes nothing returns the current state without a new revision. A retried request whose first attempt succeeded receives `409`; the client reloads.
* Each accepted change increments `events.feedback_revision`, sets `feedback_submitted_at` and appends a history entry.
* An HCR row updates its own revision, timestamp and history only when its values change.

```json
{"revision": 3, "revisedAt": "2026-12-21T09:10:00Z", "revisedByUserId": 7,
 "changes": [{"eventDishId": 501, "field": "leftoverQuantity", "from": 7.5, "to": 9.0}]}
```

---

## 10. Historical Record Generation and Retrieval

### 10.1 Feature source
| Case | `feature_source` | Pre-event columns come from |
| :--- | :--- | :--- |
| Locked prediction | `PREDICTION_SNAPSHOT` | That prediction's snapshot and guest-count snapshot. |
| No prediction | `EVENT_AT_FEEDBACK` | The event and menu as frozen at first feedback. |

For a line absent from the source snapshot (unplanned or removed), event fields still come from the snapshot and dish attributes come from the current dish. Later dish or event edits never rewrite pre-event columns.

Once feedback starts, `PUT /api/events/{id}` returns `409`.

An event can be created or edited after it happened. Such rows are stored and used by Gemini retrieval, but are not verified for ML (10.3).

### 10.2 Gemini retrieval (independent of `is_ml_eligible`)

```sql
SELECT h.*
FROM historical_consumption_records h
WHERE h.organization_id = :orgId
  AND h.dish_id = :dishId
  AND h.event_id <> :targetEventId
  AND h.event_date < :targetEventDate
  AND h.feedback_submitted_at < :asOf
  AND h.serving_status = 'SERVED'
  AND h.actual_guest_count > 0
  AND h.actual_consumed_quantity IS NOT NULL
  AND h.canonical_unit = :canonicalUnit
ORDER BY CASE WHEN h.event_type = :eventType THEN 0 ELSE 1 END,
         CASE WHEN h.meal_type = :mealType THEN 0 ELSE 1 END,
         ABS(h.actual_guest_count - :expectedGuestCount),
         h.event_date DESC,
         h.id DESC
LIMIT :topK;
```

Rows from partially reported events qualify when the row itself meets these conditions.

---

### 10.3 Verified pre-event features
For each HCR row:

```text
features_captured_at = PREDICTION_SNAPSHOT: predictions.generated_at of the locked prediction
                       EVENT_AT_FEEDBACK:   events.planned_snapshot_captured_at
features_cutoff_at   = event_date at 00:00 in the application time zone, as an Instant
features_verified_pre_event =
       features_captured_at < features_cutoff_at
   AND the source snapshot lists this row's eventDishId
```

* All timestamps come from the server's injected `Clock`. No API accepts them.
* The values are fixed when the HCR row is created; corrections to outcomes do not change them. A line's row created later uses the same frozen source.
* The cutoff is deliberately strict: no meal start time is stored, so anything recorded on the event date itself is unverified.
* Any late change to the planned snapshot moves its capture time, so every `EVENT_AT_FEEDBACK` row of that event becomes unverified.
* Rows that fail get the warning `PRE_EVENT_FEATURES_UNVERIFIED`. They stay in history and Gemini retrieval.

This proves when FoodWise recorded the values, not that they were true. It does not protect against direct database writes or a wrong server clock.

---

## 11. ML Eligibility

`MlEligibilityEvaluator` sets the flag; it defaults to `FALSE`. All must hold:

1. Event `status = COMPLETED`.
2. `actual_guest_count > 0`.
3. `serving_status = SERVED` and `added_after_prediction = false`.
4. `actual_consumed_quantity` is not NULL (0 is valid).
5. Planned and actual snapshots exist.
6. `features_verified_pre_event = true` (Section 10.3), for both feature sources.
7. No blocking data error.

**Prediction lineage is not a condition.** A study that needs forecasts adds `prediction_id IS NOT NULL` to its query. `MASS_BALANCE_MISMATCH` is a warning that consumers may filter on.

| Scenario | Lineage | Consumed / guests | Eligible |
| :--- | :--- | :--- | :---: |
| Completed wedding dish | Present | 43.0 / 185 | **TRUE** |
| Confirmed zero consumption | Present | 0.0 / 185 | **TRUE** |
| Leftover not reported | Present | 43.0 / 185 | **TRUE** |
| No prediction, features verified | NULL | 43.0 / 185 | **TRUE** |
| No prediction, event entered or edited on or after its date | NULL | 43.0 / 185 | **FALSE** |
| Prediction generated on or after the event date | Present | 43.0 / 185 | **FALSE** |
| Event still partially reported | Any | 43.0 / 185 | **FALSE** |
| `REMOVED` or `NEVER_SERVED` | Any | NULL / 185 | **FALSE** |
| Unplanned dish | NULL | 12.0 / 185 | **FALSE** |
| Zero guests | Any | 0.0 / 0 | **FALSE** |

---

## 12. Data Leakage Prevention

**Allowed inputs (X):** `event_type`, `meal_type`, `serving_style`, date-derived features, `is_festival_or_holiday`, `expected_guest_count`, `dish_category`, `food_type`, `taste_tags_json`, `canonical_unit`, and planned menu content and counts.

**Target (y):** `actual_consumed_quantity`.

**Forbidden as features of the same row:** `actual_guest_count`, `guest_count_variance`, `actual_menu_snapshot_json`, `serving_status`, `added_after_prediction`, `prepared_quantity`, `leftover_quantity`, `actual_consumed_per_guest`, `signed_prediction_error`, `absolute_error`, `absolute_percentage_error`, `waste_ratio`, `unaccounted_quantity`, `data_quality_flags_json`, `is_ml_eligible`, all feedback revision and timestamp fields, `features_captured_at`, `features_cutoff_at`, `features_verified_pre_event`, and outcome or feedback notes.

`predicted_consumption_qty` and lineage IDs are excluded by default; they are for evaluating forecasts.

`serving_status`, `added_after_prediction`, `actual_guest_count`, `features_verified_pre_event` and `is_ml_eligible` may be used to **select** training rows, not as inputs. Selection on them means the model describes planned, served dishes only.

**Lagged features** use rows with `hist.event_date < target.event_date` and `hist.feedback_submitted_at < prediction time`. For rows without a prediction, use the start of `event_date` as the prediction time.

**Known limit:** HCR keeps current values. A row revised after the cutoff is excluded rather than rebuilt as it was. Exact point-in-time reconstruction would replay the revision history.

**Splits:** chronological holdout, keeping all rows of one event on the same side. `GroupKFold(event_id)` alone does not prevent training on the future.

---

## 13. API Contracts

All endpoints require `Authorization: Bearer <JWT>` and use JSON. IDs below are illustrative.

| Method and path | Success | Errors |
| :--- | :--- | :--- |
| `POST /api/dishes` | 201 | 400, 401, 409 |
| `GET /api/dishes?active=true` | 200 | 401 |
| `PUT /api/dishes/{id}` | 200 | 400, 404, 409 |
| `POST /api/events` | 201 | 400 |
| `GET /api/events/{id}` | 200 | 404 |
| `PUT /api/events/{id}` | 200 | 400, 404, 409 |
| `POST /api/events/{id}/cancel` | 200 | 404, 409 |
| `POST /api/events/{id}/dishes` | 201 | 400, 404, 409 |
| `DELETE /api/events/{id}/dishes/{eventDishId}` | 200 | 404, 409 |
| `POST /api/events/{id}/predictions` | 201 | 400, 404, 409, 502 |
| `GET /api/events/{id}/predictions/latest` | 200 | 404 |
| `GET /api/events/{id}/feedback` | 200 | 404 |
| `PUT /api/events/{id}/feedback` | 200 | 400, 404, 409 |
| `GET /api/historical-records` | 200 | 400 |

All endpoints can also return `401`.

### 13.1 Dishes

`POST /api/dishes`
```json
{"name": "Paneer Butter Masala", "foodType": "VEG", "tasteTags": ["SAVORY", "SPICY"],
 "defaultUnit": "KG", "standardPortionQty": 0.220, "description": "House recipe"}
```
`201`
```json
{"id": 101, "name": "Paneer Butter Masala", "category": "MAIN_COURSE", "foodType": "VEG",
 "tasteTags": ["SAVORY", "SPICY"], "defaultUnit": "KG", "standardPortionQty": 0.220,
 "description": "House recipe", "active": true}
```
A `category` other than `MAIN_COURSE` returns `400`.

`GET /api/dishes?active=true` returns `200` with an array of the object above.

`PUT /api/dishes/101` (full replacement of editable fields) returns `200` with the updated object. Changing `defaultUnit` on a dish used by any event returns `409 DEFAULT_UNIT_LOCKED`; create a new dish instead. `defaultUnit` accepts only `KG`, `L` or `PIECE`, and `standardPortionQty` is in that unit.
```json
{"name": "Paneer Butter Masala", "foodType": "VEG", "tasteTags": ["SAVORY"],
 "defaultUnit": "KG", "standardPortionQty": 0.200, "description": "Milder", "active": true}
```

### 13.2 Events

`POST /api/events`
```json
{"name": "Annual Banquet", "eventDate": "2026-12-20", "eventType": "BANQUET", "mealType": "DINNER",
 "servingStyle": "BUFFET", "isFestivalOrHoliday": false, "expectedGuestCount": 200, "notes": null,
 "plannedOtherCategoryCounts": {"starterCount": 3, "dessertCount": 2, "beverageCount": 2,
   "saladCount": 1, "accompanimentCount": 1, "otherCount": 0}}
```
All six counts are required, non-negative integers. `201` returns the event detail below with an empty menu.

`GET /api/events/301`
```json
{"id": 301, "name": "Annual Banquet", "eventDate": "2026-12-20", "eventType": "BANQUET",
 "mealType": "DINNER", "servingStyle": "BUFFET", "isFestivalOrHoliday": false,
 "expectedGuestCount": 200, "actualGuestCount": null, "status": "PLANNED", "notes": null,
 "mainCourseDishes": [
   {"eventDishId": 501, "dishId": 101, "name": "Paneer Butter Masala", "unit": "KG",
    "plannedPortionQty": 0.220, "servingStatus": "PLANNED", "unplanned": false,
    "addedAfterPrediction": false, "notes": null}],
 "plannedOtherCategoryCounts": {"starterCount": 3, "dessertCount": 2, "beverageCount": 2,
   "saladCount": 1, "accompanimentCount": 1, "otherCount": 0},
 "actualOtherCategoryCounts": null, "feedbackRevision": 0, "feedbackPredictionId": null}
```

`PUT /api/events/301` takes the same body as `POST /api/events` and returns the event detail. "Full replacement" covers the event's own fields and the six planned counts **only**. It never creates, updates or deletes EventDish rows, and a body containing `mainCourseDishes` or `dishes` returns `400`. Allowed while `feedback_revision = 0` and not cancelled. Existing predictions keep their own snapshots; clients should regenerate. An identical body does not move `planned_snapshot_captured_at`.

`POST /api/events/301/cancel` (no body) returns the event detail with `"status": "CANCELLED"`. Allowed from `PLANNED` or `PREDICTED` with no feedback.

`POST /api/events/301/dishes`
```json
{"dishes": [{"dishId": 102, "plannedPortionQty": 0.160, "notes": null, "unplanned": false}]}
```
`201`
```json
{"eventId": 301, "added": [{"eventDishId": 502, "dishId": 102, "unit": "KG",
  "servingStatus": "PLANNED", "unplanned": false, "addedAfterPrediction": false}]}
```
The unit comes from the dish; a `unit` in the request is rejected. Returns `409` for a dish already on the event (unless its line is `REMOVED` and there is no feedback, which reactivates it) or a `COMPLETED` / `CANCELLED` event, and `400` for an archived dish.

`DELETE /api/events/301/dishes/502` (no body) returns `200` (Section 8.4):
```json
{"eventId": 301, "eventDishId": 502, "outcome": "MARKED_REMOVED"}
```
`outcome` is `DELETED` or `MARKED_REMOVED`. `GET /api/events/{id}` keeps listing `REMOVED` lines with that status.

### 13.3 Predictions

`POST /api/events/301/predictions` (no body) returns `201`. `GET /api/events/301/predictions/latest` returns `200` with the same shape.
```json
{"id": 12, "eventId": 301, "version": 1, "isLatest": true, "status": "SUCCESS", "stale": false,
 "predictionBasis": "HISTORY_BASED", "historicalRecordsUsed": 11, "expectedGuestCount": 200,
 "overallConfidence": "MEDIUM", "modelName": "<configured-model>", "promptVersion": "v1.3",
 "generatedAt": "2026-12-18T10:15:00Z",
 "items": [
   {"predictionItemId": 9001, "eventDishId": 501, "dishId": 101, "estimatedConsumption": 45.0,
    "unit": "KG", "confidence": "MEDIUM", "reasoning": "Close to past banquet dinners per guest.",
    "assumptions": ["Attendance near 200"]},
   {"predictionItemId": 9002, "eventDishId": 502, "dishId": 102, "estimatedConsumption": 30.0,
    "unit": "KG", "confidence": "MEDIUM", "reasoning": "Based on median consumption per guest.",
    "assumptions": []}]}
```

### 13.4 Feedback

**First, partial submission:** `PUT /api/events/301/feedback`
```json
{"expectedFeedbackRevision": 0, "predictionId": 12, "actualGuestCount": 185,
 "dishOutcomes": [{"eventDishId": 501, "dishId": 101, "servingStatus": "SERVED", "unit": "KG",
   "preparedQuantity": 52.0, "actualConsumedQuantity": 43.0, "leftoverQuantity": 7.5,
   "outcomeNotes": "Minor serving loss"}]}
```
`200`
```json
{"eventId": 301, "status": "PREDICTED", "feedbackRevision": 1, "feedbackPredictionId": 12,
 "complete": false, "unresolvedEventDishIds": [502], "missing": ["actualOtherCategoryCounts"],
 "warnings": [{"eventDishId": 501, "code": "MASS_BALANCE_MISMATCH"}]}
```

**Second submission, which completes the event:**
```json
{"expectedFeedbackRevision": 1,
 "actualOtherCategoryCounts": {"starterCount": 3, "dessertCount": 2, "beverageCount": 2,
   "saladCount": 1, "accompanimentCount": 1, "otherCount": 0},
 "feedbackNotes": "Light rain",
 "dishOutcomes": [{"eventDishId": 502, "servingStatus": "SERVED", "unit": "KG",
   "preparedQuantity": 34.0, "actualConsumedQuantity": 28.5, "leftoverQuantity": 5.0}]}
```
`200`
```json
{"eventId": 301, "status": "COMPLETED", "feedbackRevision": 2, "feedbackPredictionId": 12,
 "complete": true, "unresolvedEventDishIds": [], "missing": [],
 "warnings": [{"eventDishId": 501, "code": "MASS_BALANCE_MISMATCH"}]}
```

`unit` is required whenever a quantity is sent. `dishId`, if sent, must match the line.

`GET /api/events/301/feedback`
```json
{"eventId": 301, "status": "COMPLETED", "expectedGuestCount": 200, "actualGuestCount": 185,
 "feedbackPredictionId": 12, "feedbackRevision": 2, "feedbackNotes": "Light rain",
 "actualOtherCategoryCounts": {"starterCount": 3, "dessertCount": 2, "beverageCount": 2,
   "saladCount": 1, "accompanimentCount": 1, "otherCount": 0},
 "dishOutcomes": [
   {"eventDishId": 501, "dishId": 101, "servingStatus": "SERVED", "unit": "KG",
    "addedAfterPrediction": false, "preparedQuantity": 52.0, "actualConsumedQuantity": 43.0,
    "leftoverQuantity": 7.5, "outcomeNotes": "Minor serving loss"},
   {"eventDishId": 502, "dishId": 102, "servingStatus": "SERVED", "unit": "KG",
    "addedAfterPrediction": false, "preparedQuantity": 34.0, "actualConsumedQuantity": 28.5,
    "leftoverQuantity": 5.0, "outcomeNotes": null}],
 "revisionHistory": [
   {"revision": 1, "revisedAt": "2026-12-20T17:00:00Z", "revisedByUserId": 7,
    "changes": [{"eventDishId": 501, "field": "actualConsumedQuantity", "from": null, "to": 43.0}]},
   {"revision": 2, "revisedAt": "2026-12-20T18:00:00Z", "revisedByUserId": 7,
    "changes": [{"eventDishId": 502, "field": "actualConsumedQuantity", "from": null, "to": 28.5}]}]}
```
The history is abbreviated to one change per revision.

### 13.5 Historical records

`GET /api/historical-records?mlEligibleOnly=true&requirePredictionLineage=false&dishId=101&fromDate=2026-01-01&toDate=2026-12-31&page=0&size=50`

Both booleans default to `false`; `size` is at most 500. The example's cutoff assumes a UTC+05:30 application time zone. `200` (row abbreviated; the DTO exposes every column in camel case except `organizationId`):
```json
{"page": 0, "size": 50, "totalElements": 1,
 "content": [{"id": 7001, "eventId": 301, "dishId": 101, "eventDishId": 501,
   "predictionId": 12, "predictionItemId": 9001, "predictionVersion": 1,
   "featureSource": "PREDICTION_SNAPSHOT", "featuresCapturedAt": "2026-12-18T10:15:00Z",
   "featuresCutoffAt": "2026-12-19T18:30:00Z", "featuresVerifiedPreEvent": true,
   "eventDate": "2026-12-20", "canonicalUnit": "KG",
   "expectedGuestCount": 200, "actualGuestCount": 185, "guestCountVariance": -15,
   "predictedConsumptionQty": 45.0, "preparedQuantity": 52.0, "actualConsumedQuantity": 43.0,
   "leftoverQuantity": 7.5, "signedPredictionError": 2.0, "absoluteError": 2.0,
   "absolutePercentageError": 4.6512, "actualConsumedPerGuest": 0.232432, "wasteRatio": 0.1442,
   "unaccountedQuantity": 1.5, "dataQualityFlags": ["MASS_BALANCE_MISMATCH"],
   "isMlEligible": true, "feedbackRevision": 2}]}
```

### 13.6 Error format
```json
{"timestamp": "2026-12-20T18:00:00Z", "status": 409, "code": "FEEDBACK_REVISION_CONFLICT",
 "message": "Feedback changed since it was loaded.", "details": {"currentRevision": 2}}
```

| Status | Codes |
| :--- | :--- |
| 400 | `VALIDATION_FAILED`, `UNIT_MISMATCH`, `PREDICTION_ID_REQUIRED`, `PREDICTION_ID_NOT_ALLOWED`, `INVALID_SERVING_STATE`, `DISH_ARCHIVED` |
| 404 | `RESOURCE_NOT_FOUND` |
| 409 | `DUPLICATE_RESOURCE`, `INVALID_EVENT_STATE`, `LINEAGE_LOCKED`, `FEEDBACK_REVISION_CONFLICT`, `INPUT_CHANGED`, `DEFAULT_UNIT_LOCKED`, `PREDICTION_CONTENTION` (with `Retry-After`), `PREDICTION_WRITE_CONFLICT` |
| 500 | `INTERNAL_ERROR` |
| 502 | `AI_PROVIDER_FAILED`, `AI_RESPONSE_INVALID` |

---

## 14. Derived Metrics and Validation

### 14.1 Units

```text
Dish.default_unit = EventDish.unit = PredictionItem.unit = HCR.canonical_unit   (KG, L or PIECE)
```

`G` and `ML` are never stored. Conversion happens **only** in `UnitConversionUtil`, at the feedback request boundary:

| Accepted feedback `unit` | Line unit | Conversion |
| :--- | :--- | :--- |
| `KG` or `G` | `KG` | `G` ÷ 1000 |
| `L` or `ML` | `L` | `ML` ÷ 1000 |
| `PIECE` | `PIECE` | none |
| Anything else | | `400 UNIT_MISMATCH` |

Convert with `BigDecimal`, round `HALF_UP` to 3 decimals, then validate, store and log the converted value. Dish and event-dish APIs take canonical units only. Gemini output must already use the line unit and is rejected otherwise. HCR copies values without converting. No procedure for converting a referenced dish's unit exists, so it cannot be changed. Mass, volume and count never convert into each other **[ASSUMPTION]**.

| Where | Service validation | Failure |
| :--- | :--- | :--- |
| Attach dish | Copy `Dish.default_unit`; reject a client `unit` | `400 VALIDATION_FAILED` |
| Update dish | Changing `defaultUnit` while any EventDish references the dish | `409 DEFAULT_UNIT_LOCKED` |
| Gemini response | Item unit equals the line unit | `502 AI_RESPONSE_INVALID` |
| Feedback | Unit is convertible to the line unit | `400 UNIT_MISMATCH` |
| HCR sync and retrieval | Copy the line unit; compare only rows with the same `canonical_unit` | Internal invariant |

### 14.2 Metrics
Use `BigDecimal` with `HALF_UP` at the column's scale.

| Metric | Formula | NULL when |
| :--- | :--- | :--- |
| `guest_count_variance` | actual − expected | Never on an HCR row |
| `signed_prediction_error` | predicted − consumed (positive = over-predicted) | Either is NULL |
| `absolute_error` | abs(signed error) | Either is NULL |
| `absolute_percentage_error` | 100 × absolute error / consumed | Error NULL or consumed = 0 |
| `actual_consumed_per_guest` | consumed / actual guests | Consumed NULL or guests = 0 |
| `waste_ratio` | leftover / prepared | Either NULL or prepared = 0 |
| `unaccounted_quantity` | prepared − (consumed + leftover) | Any is NULL |

**Mass-balance warning:** if `abs(unaccounted) > max(0.05, 0.02 × prepared)`, add `MASS_BALANCE_MISMATCH`. It never blocks saving. In the example, `52 − (43 + 7.5) = 1.5` exceeds `1.04`, so dish 101 is flagged; dish 102's `0.5` is within `0.68`.

**Validation:** non-negative values within `DECIMAL(12,3)`; `PIECE` quantities may be fractional **[ASSUMPTION]**; strings within column lengths; snapshot JSON validated against its `schemaVersion`.

---

## 15. Concurrency and Transactions

### 15.1 One lock per event
Every write to an event, its dishes, predictions, feedback or HCR first locks the event row (`PESSIMISTIC_WRITE`, scoped by organization), then reads state. Isolation is `READ COMMITTED`.

### 15.2 Prediction write order
Inside the lock:
1. Recheck status, feedback revision and fingerprint; if changed, throw `INPUT_CHANGED` (no retry).
2. `nextVersion = max(version) + 1`.
3. Retire the old latest with a bulk update **before** inserting the new one.
4. Insert the Prediction, then its items.

### 15.3 Retry outside the transaction
After a failed statement PostgreSQL aborts the transaction, so no further work can run in it. Retry the whole write in a new transaction.

```java
@Service
public class PredictionFacade {   // @Transactional(propagation = Propagation.NEVER)

    public PredictionResponse generate(long orgId, long userId, long eventId) {
        PredictionInput input = readTx.execute(s -> assembler.assemble(orgId, eventId));
        GeminiResult result = gemini.predict(input); // no transaction, no lock
        // Provider or validation failure: record a FAILED run via the writer, then throw 502.

        for (int attempt = 1; ; attempt++) {
            try {
                // writeTx: PROPAGATION_REQUIRES_NEW, ISOLATION_READ_COMMITTED
                return writeTx.execute(s -> writer.persist(orgId, userId, eventId, input, result));
            } catch (DataAccessException | TransactionException e) {
                // Domain errors such as INPUT_CHANGED are other types and propagate unchanged.
                if (!retryPolicy.isVersionConflict(e)) throw toWriteError(e); // 15.3 table, no retry
                if (attempt == 3) throw new PredictionContentionException(e); // 409
                retryPolicy.backoffWithJitter(attempt); // transaction already rolled back
            }
        }
    }
}
```

The Gemini result is reused across attempts; it is not requested again. The same retry wraps the `FAILED`-run write.

**Classification.** Only a proven version-allocation conflict is retried. Read the driver's SQLSTATE and constraint name from the cause chain:

| SQLSTATE | Cause | Retry | Response |
| :--- | :--- | :---: | :--- |
| `23505` | `uq_predictions_event_version` | **Yes**, 3 attempts in total | `409 PREDICTION_CONTENTION` when exhausted |
| `23505` | `uq_predictions_one_latest` (retire step did not take effect) or any other unique constraint | No | `409 PREDICTION_WRITE_CONFLICT` |
| `55P03`, `40P01`, `40001` | Lock timeout, deadlock, serialization failure | No | `409 PREDICTION_CONTENTION` with `Retry-After` |
| `23503`, `23001`, `23514`, `23502` | FK, restrict, CHECK, NOT NULL | No | `500 INTERNAL_ERROR` (server defect) |
| anything else, or none | Cannot be classified, including a lost connection | No | `409 PREDICTION_WRITE_CONFLICT` |

Application validation errors are not database exceptions and keep their own `400` or `409` codes. After `PREDICTION_WRITE_CONFLICT` the client reads the latest prediction before trying again, because the commit outcome may be unknown.

```java
boolean isVersionConflict(Throwable error) {
    for (Throwable t = error; t != null; t = t.getCause()) {
        if (t instanceof org.postgresql.util.PSQLException pg) {
            if (!"23505".equals(pg.getSQLState())) {
                return false;
            }
            var server = pg.getServerErrorMessage();
            if (server != null && server.getConstraint() != null) {
                return "uq_predictions_event_version".equals(server.getConstraint());
            }
            // TiDB PG-compatible returns null for server.getConstraint() but includes
            // the quoted constraint name in the exception message.
            String msg = pg.getMessage();
            return msg != null && msg.contains("\"uq_predictions_event_version\"");
        }
    }
    return false;
}
```

**Constraint-name extraction rule (TiDB PG-compatible):** Always check `server.getConstraint()` (structured metadata) first, and fall back to safe matching of known constraint names (e.g., `"uq_predictions_event_version"`, `"uq_predictions_one_latest"`, `"trg_events_lineage_lock"`) in `pg.getMessage()` when `getConstraint()` is `null`. Never rely exclusively on message parsing for all database errors, and never expose raw `SQLException` messages or internal database details in API error responses.

The SQLSTATEs `23505`, `23503`, `23514`, `55P03` and message-embedded constraint names were verified on TiDB Cloud Starter PostgreSQL-compatible (`20261220-cd40ca5`); give the PostgreSQL driver `compile` scope if this class imports `PSQLException`. Log SQLSTATE and resolved constraint name internally for every failure.

For a bounded lock wait on PostgreSQL, run `SET LOCAL lock_timeout = '3s'` at the start of the write transaction; do not rely on the JPA lock-timeout hint.

### 15.4 Feedback transaction
Lock event → check revision and lineage rules (9.1) → set revision and lineage → **`saveAndFlush` the event** → update EventDishes → upsert HCR → evaluate completion and eligibility → commit.

The flush matters: `fk_hcr_locked_prediction` needs `feedback_prediction_id` in the database before HCR rows are inserted, and `IDENTITY` inserts execute immediately while entity updates are deferred.

At completion, flush `actual_menu_snapshot_json` and `status` together so `chk_events_completed` sees both. Set HCR `actual_menu_snapshot_json` and `is_ml_eligible` in the same entity update.

### 15.5 Timestamp naming and the `updated_at` strategy
* Hibernate `@CreationTimestamp` and `@UpdateTimestamp` on `Instant` fields. **No triggers and no `@PreUpdate` duplicates.**
* DDL `DEFAULT NOW()` covers inserts only.
* Bulk JPQL and native updates bypass Hibernate callbacks, so they set `updated_at` explicitly (in JPQL, from the injected `Clock`).

Every timestamp uses the same name in each layer (`snake_case` column, `camelCase` Java field and JSON key). All Java types are `Instant`; JSON is ISO-8601 UTC.

| Column | Java property | JSON field |
| :--- | :--- | :--- |
| `created_at` | `createdAt` | not exposed |
| `updated_at` | `updatedAt` | not exposed |
| `generated_at` | `generatedAt` | `generatedAt` |
| `feedback_submitted_at` | `feedbackSubmittedAt` | `feedbackSubmittedAt` (historical records) |
| `planned_snapshot_captured_at` | `plannedSnapshotCapturedAt` | not exposed |
| `features_captured_at` | `featuresCapturedAt` | `featuresCapturedAt` |
| `features_cutoff_at` | `featuresCutoffAt` | `featuresCutoffAt` |

`revisedAt` (revision history) and `timestamp` (error body) are JSON-only fields with no column.

The property names used in JPQL are the Java field names, not the column names:

```java
@Entity @Table(name = "predictions")
public class Prediction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "organization_id", nullable = false) private Long organizationId;
    @Column(name = "event_id", nullable = false)        private Long eventId;
    @Column(name = "is_latest", nullable = false)       private boolean latest;
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)      private Instant updatedAt;
    // remaining columns omitted here
}
```

```java
@Modifying(flushAutomatically = true)
@Query("""
    update Prediction p set p.latest = false, p.updatedAt = :now
    where p.organizationId = :orgId and p.eventId = :eventId and p.latest = true
    """)
int retireLatest(@Param("orgId") Long orgId, @Param("eventId") Long eventId,
                 @Param("now") Instant now);
```
Do not load the old latest Prediction as a managed entity before this call; it would stay stale in the persistence context.

---

## 16. Database Compatibility

| Target | Status of this DDL |
| :--- | :--- |
| **TiDB Cloud Starter, PostgreSQL-compatible** | **Verified (with v1.3.2 adaptations).** Executed in isolated database `foodwise_migration_test` (`PostgreSQL 17.0 (TiDB Cloud Starter with PostgreSQL compatibility. 20261220-cd40ca5)`). See `docs/FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md`. |
| **PostgreSQL 16+** | Baseline. Compatible with v1.3.2 (`USING ERRCODE = '23514'` and structured + fallback constraint extraction work on PostgreSQL 16+ as well). |
| **TiDB Cloud Starter, MySQL-compatible** | **This DDL will not run unchanged.** A separate MySQL dialect schema and driver would be needed. |

**PostgreSQL-compatible Starter (Verified Findings):**
* **Passed:** Identity columns (`GENERATED BY DEFAULT AS IDENTITY`), `JSONB` types/operators/defaults, `CHECK` constraints (`23514`), 2–6 column composite FKs (`23503`), circular FK (`fk_events_feedback_prediction`), partial unique index (`uq_predictions_one_latest`, `23505`), `ON UPDATE RESTRICT` (`23503`), `SELECT ... FOR UPDATE`, `SET LOCAL lock_timeout` (`55P03`), and Hibernate `7.4.18.Final` `ddl-auto=validate` (`PostgreSQLDialect`).
* **Adapted in v1.3.2:**
  1. `enforce_event_lineage_lock()` uses `USING ERRCODE = '23514'` (named condition `'check_violation'` failed with `SQLSTATE 42704`) and embeds `trg_events_lineage_lock` in the exception message.
  2. `PSQLException.getServerErrorMessage().getConstraint()` returns `null`; backend error classification checks structured metadata first and falls back to safe message parsing.
* `SERIALIZABLE` is not supported and deferred FK checks are not enforced. This design uses neither.
* Foreign-key dependency handling on `DROP TABLE` differs: drop referencing constraints first.

**MySQL-compatible Starter** would need, at least: `AUTO_INCREMENT`, `JSON` instead of `JSONB`, `DATETIME(6)` or `TIMESTAMP(6)` in UTC, different JSON defaults, a rewritten lineage trigger, a way to express one-latest (partial index support depends on TiDB release and tier), and verified CHECK and FK enforcement settings.

---

## 17. Spring Boot / JPA Implementation Guidance

* **Packages:** `dish`, `event`, `prediction`, `feedback`, `history`, `ai`, `common.tenant`.
* **Mapping:** map FK columns as scalar `Long` fields. Overlapping composite FKs make `@ManyToOne` mappings error-prone. Because Hibernate then knows nothing about dependencies, save parents before children and flush where stated.
* **Constraints stay in SQL.** Apply the DDL through the project's existing schema mechanism **[VERIFY]** and run with `spring.jpa.hibernate.ddl-auto=validate`, never `update`.
* **Types:** `DECIMAL → BigDecimal`, `SMALLINT → Short`, `TIMESTAMPTZ → Instant`, JSONB → `@JdbcTypeCode(SqlTypes.JSON)` **[VERIFY Hibernate 6+]**.
* **Patch DTOs:** a plain record cannot tell omitted from `null`. Use a mutable DTO whose setters record presence, or read a `JsonNode`. This applies to `predictionId` too (9.1).
* **Components:** `TenantContextService`, `UnitConversionUtil`, `MenuSnapshotBuilder`, `PredictionFacade`, `PredictionWriter`, `FeedbackService`, `HistoricalRecordSyncService`, `HistoricalRetrievalService`, `GeminiClient`, `GeminiResponseValidator`, `DerivedMetricsCalculator`, `MlEligibilityEvaluator`.
* **Clock:** inject one `java.time.Clock` for capture times, cutoffs and bulk updates.
* **Secrets and limits:** Gemini key from environment or secret store; model name, `topK`, timeouts and time zone in configuration.

```java
public interface EventRepository extends JpaRepository<Event, Long> {

    Optional<Event> findByIdAndOrganizationId(Long id, Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id and e.organizationId = :orgId")
    Optional<Event> lockByIdAndOrg(@Param("id") Long id, @Param("orgId") Long orgId);
}
```

---

## 18. Integration Test Cases

Run against the real target database (for example PostgreSQL in Testcontainers), not H2.

| ID | Test | Expected |
| :--- | :--- | :--- |
| T01 | Read another organization's dish, event or history | 404 / no rows |
| T02 | Insert EventDish joining two organizations | FK violation |
| T03 | Set feedback prediction from another event | FK violation / 404 |
| T04 | PredictionItem with another event's EventDish | FK violation |
| T05 | HCR with mismatched dish and EventDish | FK violation |
| T06 | HCR with wrong prediction version | FK violation |
| T07 | HCR with a prediction other than the locked one | FK violation |
| T08 | HCR with partial lineage | CHECK violation |
| T09 | Two latest predictions for an event | Unique violation |
| T10 | Concurrent generation requests | Unique versions, one latest |
| T11 | Forced conflict on `uq_predictions_event_version` | Retry in a new transaction succeeds |
| T12 | Event edited during the Gemini call | 409 `INPUT_CHANGED` |
| T13 | Gemini invalid output | FAILED run stored, previous latest kept |
| T14 | Partial feedback, then completion | Status and HCR follow 9.5 and 9.6 |
| T15 | Outcomes before guest count, then guest count | All HCR rows backfilled |
| T16 | Consumed `0` | Stored as 0, APE NULL, eligible |
| T17 | Omitted field against explicit `null` | Unchanged against cleared |
| T18 | `REMOVED` / `NEVER_SERVED` with consumption | 400 / CHECK violation |
| T19 | Completed no-prediction event | Lineage NULL, eligible |
| T20 | Unplanned dish | Flagged, not eligible |
| T21 | Change locked lineage | 409 `LINEAGE_LOCKED` |
| T22 | Stale `expectedFeedbackRevision` | 409 |
| T23 | One invalid dish in a batch | Nothing saved |
| T24 | Predict after feedback starts | 409 |
| T25 | Retrieval with target, future and late-submitted rows | All excluded |
| T26 | Zero guests | Per-guest NULL, not eligible |
| T27 | Very small actual against large forecast | APE stored without overflow |
| T28 | Delete a referenced EventDish or Dish | FK violation |
| T29 | Bulk retire of latest | `updated_at` advances |

**v1.3.1 corrections**

| ID | Area | Test | Expected |
| :--- | :---: | :--- | :--- |
| T30 | A | No-prediction event captured before the cutoff, completed | Verified and eligible |
| T31 | A | Same event created, or planned data edited, on or after the event date | Unverified, not eligible, still retrieved for Gemini |
| T32 | A | Capture time exactly at the cutoff; prediction generated on the event date | Unverified |
| T33 | A | Set `is_ml_eligible` with unverified features; set verified with capture after cutoff | CHECK violation |
| T34 | A | Identical `PUT`, notes-only edit, or dish rename | Capture time unchanged |
| T35 | B | `PUT` event after predictions exist | Lines and predictions untouched; body with dishes returns 400 |
| T36 | B | Delete unreferenced line; delete referenced line | `DELETED`; `MARKED_REMOVED`, items intact, latest `stale` |
| T37 | B | Reattach removed dish; delete after feedback starts | Same `eventDishId`; 409 |
| T38 | C | Lock NULL, then send a prediction ID | 409; direct SQL update rejected by trigger |
| T39 | C | Replace or null a locked ID; reset revision to 0 | 409 / trigger rejection |
| T40 | D | EventDish, item or HCR with a different unit | FK violation |
| T41 | D | Change unit of a referenced and an unreferenced dish | 409 / FK violation; allowed |
| T42 | D | Feedback in `G` on a `KG` line; in `ML` on a `KG` line | Converted; 400 `UNIT_MISMATCH` |
| T43 | E | Each row of the 15.3 table, including FK, CHECK, NOT NULL, lock timeout and an exception with no SQLSTATE | Only the version constraint is retried; listed response returned |
| T44 | E | Version conflict on all three attempts | Three separate transactions, Gemini called once, `409 PREDICTION_CONTENTION` |
| T45 | F | The four line histories in 9.3, locked to v1 and to v2 | Flags as tabled |
| T46 | G | `retireLatest` query at application start and at run time | Query validates; one row retired |

**Lineage transitions (service tests; A and B are successful predictions of the event)**

| ID | State before | `predictionId` sent | Expected |
| :--- | :--- | :--- | :--- |
| T47 | Feedback not started, predictions exist | A | Locked to A |
| T48 | Feedback not started, predictions exist | omitted or `null` | 400 `PREDICTION_ID_REQUIRED`, still unset |
| T49 | Feedback not started, no predictions | omitted or `null` | Locked to none |
| T50 | Feedback not started, no predictions | any ID | 400 `PREDICTION_ID_NOT_ALLOWED`, still unset |
| T51 | Feedback not started | request rejected for another reason | Nothing locked |
| T52 | Locked to none | omitted or `null` | Accepted, stays none |
| T53 | Locked to none | any ID | 409 `LINEAGE_LOCKED` |
| T54 | Locked to A | omitted or A | Accepted, stays A |
| T55 | Locked to A | `null` | 409 `LINEAGE_LOCKED` |
| T56 | Locked to A | B | 409 `LINEAGE_LOCKED` |

---

## 19. Implementation Sequence

1. Verify `organizations.id` / `users.id` types, the database target and the schema mechanism.
2. Apply the Section 6 DDL; run T02–T09, T33 and T38–T41 as SQL tests.
3. Build tenant context, unit conversion, snapshot builder, entities and repositories.
4. Build dish, event and event-dish APIs, including line removal and snapshot capture times (T34–T37).
5. Build feedback, lineage lock, derived metrics, HCR sync, feature verification and ML eligibility (T30–T32, T42, T45, T47–T56).
6. Build retrieval, Gemini client and validator, then the locked prediction writer and retry facade (T43, T44, T46).
7. Build historical-record query and export.
8. Run the full test list, including concurrency tests.

---

## 20. Unresolved Assumptions and Verification Requirements

| # | Item |
| :--- | :--- |
| 1 | **[VERIFIED]** `organizations.id` and `users.id` are `BIGINT` (`GENERATED BY DEFAULT AS IDENTITY`) primary keys in `foodwise`, and `users.organization_id` maps each user to an organization. |
| 2 | **[VERIFIED]** TiDB Cloud Starter PG-compatible (`20261220-cd40ca5`) tested in `foodwise_migration_test`; v1.3.2 incorporates the two required adaptations. |
| 3 | **[VERIFIED]** Spring Boot `4.2.1` / Hibernate `7.4.18.Final` (`ddl-auto=validate` passed). `application.properties` currently defaults `ddl-auto` to `update` and must be switched to `validate` with SQL-managed migrations. |
| 4 | **[ASSUMPTION]** Canonical units are `KG`, `L`, `PIECE`; `PIECE` may be fractional. |
| 5 | **[ASSUMPTION]** Values for `prediction_basis` and confidence; `food_type`, `event_type`, `meal_type`, `serving_style` enums are application-owned. |
| 6 | **[ASSUMPTION]** Meaning of `REMOVED` against `NEVER_SERVED`. |
| 7 | **[ASSUMPTION]** Actual other-category counts are required for completion. |
| 8 | **[ASSUMPTION]** One configured time zone; no predictions for past-dated events. |
| 9 | **[VERIFY]** Gemini model, structured-output schema support, timeouts and data-handling terms. |
| 10 | **[ASSUMPTION]** The cutoff is the start of the event date. Same-day planning is excluded from ML training. |
| 11 | **[VERIFY]** Server clock synchronization, and that nothing outside this service writes these tables. |
| 12 | **[VERIFIED]** PostgreSQL JDBC driver (`42.7.15`) is currently `runtime` scope in `pom.xml` (must be `compile` scope if importing `PSQLException`). SQLSTATEs `23503`, `23505`, `23514`, `55P03` verified; `ServerErrorMessage.getConstraint()` is `null` (use structured + fallback parsing). |

---

## 21. Final Architecture Summary

Six core entities alongside the existing `Organization` and `User`. Main-course dishes are tracked individually; other categories are counts. Composite foreign keys keep tenant, event and lineage consistent. One locked prediction (or a locked "none") per event's feedback. Partial feedback is safe and completion is explicit. ML eligibility does not depend on lineage but does require verified pre-event features; Gemini retrieval depends on neither. Referenced menu lines are marked removed, never deleted, and one unit applies from Dish to history.
