# FoodWise Backend — Entity Reference

**Authoritative Sources:**
- JPA Entities in `backend/src/main/java/com/foodwise/backend/`
- Core DDL in [v1.3.2_core_module.sql](../../backend/src/main/resources/db/schema/v1.3.2_core_module.sql)

> Note: This document describes **database entities**, not API response DTOs. See [API_CONTRACT.md](API_CONTRACT.md) for JSON shapes.

---

## A. Entity Inventory (8 Implemented Entities)

| Entity | Table | Package | Purpose |
|---|---|---|---|
| `Organization` | `organizations` | `entity` | Tenant/business account |
| `User` | `users` | `entity` | Authenticated user account belonging to one organization |
| `Dish` | `dishes` | `dish` | Organization-scoped Main Course dish catalog item |
| `Event` | `events` | `event` | Meal/catering event with planned/actual snapshots and feedback lineage lock |
| `EventDish` | `event_dishes` | `event` | Individual Main Course line item attached to an event |
| `Prediction` | `predictions` | `prediction` | Versioned Gemini prediction run for an event |
| `PredictionItem` | `prediction_items` | `prediction` | Dish-level predicted consumption item inside a prediction |
| `HistoricalConsumptionRecord` | `historical_consumption_records` | `history` | Row-wise ML-ready historical record for one `(event_id, dish_id)` pair |

---

### A.1 `Organization` (`organizations`)

| Java Property | Java Type | Column | SQL / Length | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT` identity | No | auto | PK (`GenerationType.IDENTITY`) |
| `organizationName` | `String` | `organization_name` | `VARCHAR(150)` | No | — | Business name |
| `organizationType` | `OrganizationType` | `organization_type` | `VARCHAR(50)` | No | — | Enum string |
| `addressLine` | `String` | `address_line` | `VARCHAR(200)` | No | — | Street address |
| `city` | `String` | `city` | `VARCHAR(100)` | No | — | City |
| `state` | `String` | `state` | `VARCHAR(100)` | Yes | `NULL` | Optional |
| `postalCode` | `String` | `postal_code` | `VARCHAR(20)` | Yes | `NULL` | Optional |
| `country` | `String` | `country` | `VARCHAR(2)` | No | — | ISO 3166-1 alpha-2 |
| `createdAt` | `Instant` | `created_at` | `TIMESTAMPTZ` | No | `@PrePersist` | `updatable = false` |
| `updatedAt` | `Instant` | `updated_at` | `TIMESTAMPTZ` | No | `@PrePersist/@PreUpdate` | Updated on save |
| `users` | `List<User>` | — | — | — | `[]` | `@OneToMany(mappedBy = "organization", fetch = LAZY)` |

---

### A.2 `User` (`users`)

| Java Property | Java Type | Column | SQL / Length | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT` identity | No | auto | PK |
| `organization` | `Organization` | `organization_id` | `BIGINT` | No | — | FK → `organizations(id)`; `@ManyToOne(fetch = LAZY, optional = false)` |
| `fullName` | `String` | `full_name` | `VARCHAR(100)` | No | — | Display name |
| `email` | `String` | `email` | `VARCHAR(254)` | No | — | Unique |
| `passwordHash` | `String` | `password_hash` | `VARCHAR(255)` | No | — | BCrypt hash (never exposed) |
| `createdAt` | `Instant` | `created_at` | `TIMESTAMPTZ` | No | `@PrePersist` | `updatable = false` |
| `updatedAt` | `Instant` | `updated_at` | `TIMESTAMPTZ` | No | `@PrePersist/@PreUpdate` | Updated on save |

---

### A.3 `Dish` (`dishes`)

| Java Property | Java Type | Column | SQL Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT` identity | No | auto | PK |
| `organizationId` | `Long` | `organization_id` | `BIGINT` | No | — | FK → `organizations(id)` `ON DELETE RESTRICT` |
| `name` | `String` | `name` | `VARCHAR(120)` | No | — | Display name |
| `normalizedName` | `String` | `normalized_name` | `VARCHAR(120)` | No | — | Unique per org (`uq_dishes_org_norm_name`) |
| `category` | `DishCategory` | `category` | `VARCHAR(24)` | No | `'MAIN_COURSE'` | `chk_dishes_main_course_only` |
| `foodType` | `FoodType` | `food_type` | `VARCHAR(16)` | No | — | Enum string |
| `tasteTags` | `List<String>` | `taste_tags_json` | `JSONB` | No | `'[]'::jsonb` | `@JdbcTypeCode(SqlTypes.JSON)` |
| `defaultUnit` | `CanonicalUnit` | `default_unit` | `VARCHAR(16)` | No | — | `KG`, `L`, `PIECE` (`chk_dishes_unit`) |
| `standardPortionQty` | `BigDecimal` | `standard_portion_qty` | `DECIMAL(12,3)` | Yes | `NULL` | `>= 0` (`chk_dishes_portion_nonneg`) |
| `description` | `String` | `description` | `VARCHAR(500)` | Yes | `NULL` | Optional |
| `active` | `boolean` | `active` | `BOOLEAN` | No | `TRUE` | Soft-archive flag |
| `createdAt` | `Instant` | `created_at` | `TIMESTAMPTZ` | No | `NOW()` | `@CreationTimestamp`, `updatable = false` |
| `updatedAt` | `Instant` | `updated_at` | `TIMESTAMPTZ` | No | `NOW()` | `@UpdateTimestamp` |

- **Unique:** `(organization_id, id)`, `(organization_id, id, default_unit)`, `(organization_id, normalized_name)`
- **Index:** `idx_dishes_org_active (organization_id, active)`

---

### A.4 `Event` (`events`)

| Java Property | Java Type | Column | SQL Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT` identity | No | auto | PK |
| `organizationId` | `Long` | `organization_id` | `BIGINT` | No | — | FK → `organizations(id)` `ON DELETE RESTRICT` |
| `createdByUserId` | `Long` | `created_by_user_id` | `BIGINT` | Yes | `NULL` | FK → `users(id)` `ON DELETE RESTRICT` |
| `feedbackPredictionId` | `Long` | `feedback_prediction_id` | `BIGINT` | Yes | `NULL` | Circular FK → `predictions(organization_id, event_id, id)` |
| `name` | `String` | `name` | `VARCHAR(160)` | No | — | Event name |
| `eventDate` | `LocalDate` | `event_date` | `DATE` | No | — | Scheduled date |
| `eventType` | `EventType` | `event_type` | `VARCHAR(32)` | No | — | Enum string |
| `mealType` | `MealType` | `meal_type` | `VARCHAR(24)` | No | — | Enum string |
| `servingStyle` | `ServingStyle` | `serving_style` | `VARCHAR(24)` | No | `'BUFFET'` | Enum string |
| `festivalOrHoliday` | `boolean` | `is_festival_or_holiday` | `BOOLEAN` | No | `FALSE` | Flag |
| `expectedGuestCount` | `Integer` | `expected_guest_count` | `INTEGER` | No | — | `> 0` (`chk_events_expected_guests`) |
| `actualGuestCount` | `Integer` | `actual_guest_count` | `INTEGER` | Yes | `NULL` | `>= 0` (`chk_events_actual_guests`) |
| `status` | `EventStatus` | `status` | `VARCHAR(20)` | No | `'PLANNED'` | `PLANNED`, `PREDICTED`, `COMPLETED`, `CANCELLED` |
| `notes` | `String` | `notes` | `VARCHAR(1000)` | Yes | `NULL` | Optional |
| `plannedMenuSnapshot` | `Map<String,Object>` | `planned_menu_snapshot_json` | `JSONB` | No | — | Main courses + `otherCategoryCounts` |
| `plannedSnapshotCapturedAt` | `Instant` | `planned_snapshot_captured_at` | `TIMESTAMPTZ` | No | `NOW()` | Capture timestamp |
| `actualMenuSnapshot` | `Map<String,Object>` | `actual_menu_snapshot_json` | `JSONB` | Yes | `NULL` | Set at feedback |
| `feedbackRevision` | `Integer` | `feedback_revision` | `INTEGER` | No | `0` | `>= 0`, increments per feedback PUT |
| `feedbackRevisionHistory` | `List<Map<String,Object>>` | `feedback_revision_history_json` | `JSONB` | No | `'[]'::jsonb` | Audit trail |
| `feedbackSubmittedAt` | `Instant` | `feedback_submitted_at` | `TIMESTAMPTZ` | Yes | `NULL` | Non-null iff `feedback_revision > 0` |
| `feedbackNotes` | `String` | `feedback_notes` | `VARCHAR(1000)` | Yes | `NULL` | Optional |
| `createdAt` | `Instant` | `created_at` | `TIMESTAMPTZ` | No | `NOW()` | `@CreationTimestamp` |
| `updatedAt` | `Instant` | `updated_at` | `TIMESTAMPTZ` | No | `NOW()` | `@UpdateTimestamp` |

- **Unique:** `(organization_id, id)`, `(organization_id, id, feedback_prediction_id)`
- **Index:** `idx_events_org_status_date (organization_id, status, event_date DESC)`
- **Trigger:** `trg_events_lineage_lock` (locks `feedback_prediction_id` and prevents decrementing `feedback_revision` once `feedback_revision > 0`; raises `SQLSTATE 23514`).

---

### A.5 `EventDish` (`event_dishes`)

| Java Property | Java Type | Column | SQL Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT` identity | No | auto | PK |
| `organizationId` | `Long` | `organization_id` | `BIGINT` | No | — | FK → `organizations(id)` |
| `eventId` | `Long` | `event_id` | `BIGINT` | No | — | Composite FK → `events(organization_id, id)` |
| `dishId` | `Long` | `dish_id` | `BIGINT` | No | — | Composite FK → `dishes(organization_id, id, default_unit)` `ON UPDATE RESTRICT` |
| `unit` | `CanonicalUnit` | `unit` | `VARCHAR(16)` | No | — | Must match `dishes.default_unit` |
| `plannedPortionQty` | `BigDecimal` | `planned_portion_qty` | `DECIMAL(12,3)` | Yes | `NULL` | `>= 0` |
| `notes` | `String` | `notes` | `VARCHAR(500)` | Yes | `NULL` | Optional |
| `unplanned` | `boolean` | `unplanned` | `BOOLEAN` | No | `FALSE` | See `chk_ed_unplanned_flag` |
| `addedAfterPrediction` | `boolean` | `added_after_prediction` | `BOOLEAN` | No | `FALSE` | True if added after event prediction |
| `servingStatus` | `DishServingStatus` | `serving_status` | `VARCHAR(20)` | No | `'PLANNED'` | `PLANNED`, `SERVED`, `REMOVED`, `NEVER_SERVED` |
| `preparedQuantity` | `BigDecimal` | `prepared_quantity` | `DECIMAL(12,3)` | Yes | `NULL` | `>= 0`; NULL when `PLANNED` or `REMOVED` |
| `actualConsumedQuantity` | `BigDecimal` | `actual_consumed_quantity` | `DECIMAL(12,3)` | Yes | `NULL` | `>= 0`; only when `SERVED` |
| `leftoverQuantity` | `BigDecimal` | `leftover_quantity` | `DECIMAL(12,3)` | Yes | `NULL` | `>= 0`; NULL when `PLANNED` or `REMOVED` |
| `outcomeNotes` | `String` | `outcome_notes` | `VARCHAR(500)` | Yes | `NULL` | Optional |
| `createdAt` | `Instant` | `created_at` | `TIMESTAMPTZ` | No | `NOW()` | `@CreationTimestamp` |
| `updatedAt` | `Instant` | `updated_at` | `TIMESTAMPTZ` | No | `NOW()` | `@UpdateTimestamp` |

- **Unique:** `(event_id, dish_id)`, `(organization_id, event_id, id, dish_id, unit)`
- **Index:** `idx_event_dishes_dish_event (dish_id, event_id)`

---

### A.6 `Prediction` (`predictions`)

| Java Property | Java Type | Column | SQL Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT` identity | No | auto | PK |
| `organizationId` | `Long` | `organization_id` | `BIGINT` | No | — | FK → `organizations(id)` |
| `eventId` | `Long` | `event_id` | `BIGINT` | No | — | Composite FK → `events(organization_id, id)` |
| `requestedByUserId` | `Long` | `requested_by_user_id` | `BIGINT` | Yes | `NULL` | FK → `users(id)` |
| `version` | `Integer` | `version` | `INTEGER` | No | — | `>= 1`, unique per event |
| `latest` | `boolean` | `is_latest` | `BOOLEAN` | No | `FALSE` | Partial unique index `WHERE is_latest = TRUE` |
| `status` | `PredictionStatus` | `status` | `VARCHAR(20)` | No | — | `SUCCESS`, `FAILED` |
| `predictionBasis` | `PredictionBasis` | `prediction_basis` | `VARCHAR(32)` | No | — | `HISTORY_BASED`, `PARTIAL_HISTORY`, `COLD_START` |
| `historicalRecordsUsed` | `Integer` | `historical_records_used` | `INTEGER` | No | `0` | `>= 0` |
| `expectedGuestCountSnapshot` | `Integer` | `expected_guest_count_snapshot` | `INTEGER` | No | — | `> 0` |
| `plannedMenuSnapshot` | `Map<String,Object>` | `planned_menu_snapshot_json` | `JSONB` | No | — | Snapshot at prediction time |
| `modelName` | `String` | `model_name` | `VARCHAR(80)` | No | — | e.g. `gemini-3.5-flash-lite` |
| `promptVersion` | `String` | `prompt_version` | `VARCHAR(24)` | No | `'v1.3'` | Prompt template version |
| `overallConfidence` | `ConfidenceLevel` | `overall_confidence` | `VARCHAR(16)` | Yes | `NULL` | `LOW`, `MEDIUM`, `HIGH` |
| `failureReason` | `String` | `failure_reason` | `VARCHAR(500)` | Yes | `NULL` | Required when `FAILED` |
| `generatedAt` | `Instant` | `generated_at` | `TIMESTAMPTZ` | No | `NOW()` | Generation timestamp |
| `createdAt` | `Instant` | `created_at` | `TIMESTAMPTZ` | No | `NOW()` | `@CreationTimestamp` |
| `updatedAt` | `Instant` | `updated_at` | `TIMESTAMPTZ` | No | `NOW()` | `@UpdateTimestamp` |

- **Unique:** `(event_id, version)`, `(organization_id, event_id, id)`, `(organization_id, event_id, id, version)`
- **Indexes:** `uq_predictions_one_latest (event_id) WHERE is_latest = TRUE`, `idx_predictions_org_event_latest (organization_id, event_id, is_latest)`

---

### A.7 `PredictionItem` (`prediction_items`)

| Java Property | Java Type | Column | SQL Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT` identity | No | auto | PK |
| `organizationId` | `Long` | `organization_id` | `BIGINT` | No | — | FK → `organizations(id)` |
| `eventId` | `Long` | `event_id` | `BIGINT` | No | — | Part of composite FKs |
| `predictionId` | `Long` | `prediction_id` | `BIGINT` | No | — | Composite FK → `predictions` |
| `eventDishId` | `Long` | `event_dish_id` | `BIGINT` | No | — | Composite FK → `event_dishes` |
| `dishId` | `Long` | `dish_id` | `BIGINT` | No | — | Unique with `prediction_id` |
| `estimatedConsumption` | `BigDecimal` | `estimated_consumption` | `DECIMAL(12,3)` | No | — | `>= 0` |
| `unit` | `CanonicalUnit` | `unit` | `VARCHAR(16)` | No | — | Matches `event_dishes.unit` |
| `confidence` | `ConfidenceLevel` | `confidence` | `VARCHAR(16)` | No | — | `LOW`, `MEDIUM`, `HIGH` |
| `reasoning` | `String` | `reasoning` | `VARCHAR(1000)` | Yes | `NULL` | AI explanation |
| `assumptions` | `List<String>` | `assumptions_json` | `JSONB` | No | `'[]'::jsonb` | AI assumptions |
| `createdAt` | `Instant` | `created_at` | `TIMESTAMPTZ` | No | `NOW()` | `@CreationTimestamp` |
| `updatedAt` | `Instant` | `updated_at` | `TIMESTAMPTZ` | No | `NOW()` | `@UpdateTimestamp` |

- **Unique:** `(prediction_id, dish_id)`, `(organization_id, event_id, prediction_id, id, event_dish_id, dish_id)`
- **Index:** `idx_pred_items_event_dish (event_dish_id)`

---

### A.8 `HistoricalConsumptionRecord` (`historical_consumption_records`)

| Java Property | Java Type | Column | SQL Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT` identity | No | auto | PK |
| `organizationId` | `Long` | `organization_id` | `BIGINT` | No | — | FK → `organizations(id)` |
| `eventId` | `Long` | `event_id` | `BIGINT` | No | — | Composite FK → `events` |
| `dishId` | `Long` | `dish_id` | `BIGINT` | No | — | Composite FK → `dishes` |
| `eventDishId` | `Long` | `event_dish_id` | `BIGINT` | No | — | Composite FK → `event_dishes` |
| `predictionId` | `Long` | `prediction_id` | `BIGINT` | Yes | `NULL` | All-or-none lineage |
| `predictionItemId` | `Long` | `prediction_item_id` | `BIGINT` | Yes | `NULL` | All-or-none lineage |
| `predictionVersion` | `Integer` | `prediction_version` | `INTEGER` | Yes | `NULL` | All-or-none lineage |
| `featureSource` | `FeatureSource` | `feature_source` | `VARCHAR(24)` | No | — | `PREDICTION_SNAPSHOT` or `EVENT_AT_FEEDBACK` |
| `featuresCapturedAt` | `Instant` | `features_captured_at` | `TIMESTAMPTZ` | No | — | Feature capture time |
| `featuresCutoffAt` | `Instant` | `features_cutoff_at` | `TIMESTAMPTZ` | No | — | Pre-event cutoff |
| `featuresVerifiedPreEvent` | `boolean` | `features_verified_pre_event` | `BOOLEAN` | No | `FALSE` | Must be `< cutoff` when true |
| `eventDate` | `LocalDate` | `event_date` | `DATE` | No | — | Event date |
| `dayOfWeek` | `Short` | `day_of_week` | `SMALLINT` | No | — | `1..7` |
| `monthOfYear` | `Short` | `month_of_year` | `SMALLINT` | No | — | `1..12` |
| `eventType` | `EventType` | `event_type` | `VARCHAR(32)` | No | — | Enum string |
| `mealType` | `MealType` | `meal_type` | `VARCHAR(24)` | No | — | Enum string |
| `servingStyle` | `ServingStyle` | `serving_style` | `VARCHAR(24)` | No | — | Enum string |
| `festivalOrHoliday` | `boolean` | `is_festival_or_holiday` | `BOOLEAN` | No | `FALSE` | Flag |
| `dishCategory` | `DishCategory` | `dish_category` | `VARCHAR(24)` | No | `'MAIN_COURSE'` | Main course only |
| `foodType` | `FoodType` | `food_type` | `VARCHAR(16)` | No | — | Enum string |
| `tasteTags` | `List<String>` | `taste_tags_json` | `JSONB` | No | `'[]'::jsonb` | JSON array |
| `canonicalUnit` | `CanonicalUnit` | `canonical_unit` | `VARCHAR(16)` | No | — | `KG`, `L`, `PIECE` |
| `expectedGuestCount` | `Integer` | `expected_guest_count` | `INTEGER` | No | — | `> 0` |
| `actualGuestCount` | `Integer` | `actual_guest_count` | `INTEGER` | No | — | `>= 0` |
| `guestCountVariance` | `Integer` | `guest_count_variance` | `INTEGER` | No | — | `= actual - expected` |
| `plannedMenuSnapshot` | `Map<String,Object>` | `planned_menu_snapshot_json` | `JSONB` | No | — | Snapshot |
| `actualMenuSnapshot` | `Map<String,Object>` | `actual_menu_snapshot_json` | `JSONB` | Yes | `NULL` | Snapshot |
| `addedAfterPrediction` | `boolean` | `added_after_prediction` | `BOOLEAN` | No | `FALSE` | If true, `prediction_id` must be NULL |
| `servingStatus` | `DishServingStatus` | `serving_status` | `VARCHAR(20)` | No | — | `SERVED`, `REMOVED`, `NEVER_SERVED` |
| `predictedConsumptionQty` | `BigDecimal` | `predicted_consumption_qty` | `DECIMAL(12,3)` | Yes | `NULL` | NULL iff `prediction_id` is NULL |
| `preparedQuantity` | `BigDecimal` | `prepared_quantity` | `DECIMAL(12,3)` | Yes | `NULL` | `>= 0` |
| `actualConsumedQuantity` | `BigDecimal` | `actual_consumed_quantity` | `DECIMAL(12,3)` | Yes | `NULL` | `>= 0`; only when `SERVED` |
| `leftoverQuantity` | `BigDecimal` | `leftover_quantity` | `DECIMAL(12,3)` | Yes | `NULL` | `>= 0` |
| `signedPredictionError` | `BigDecimal` | `signed_prediction_error` | `DECIMAL(12,3)` | Yes | `NULL` | Derived metric |
| `absoluteError` | `BigDecimal` | `absolute_error` | `DECIMAL(12,3)` | Yes | `NULL` | `>= 0` |
| `absolutePercentageError` | `BigDecimal` | `absolute_percentage_error` | `DECIMAL(20,4)` | Yes | `NULL` | `>= 0` |
| `actualConsumedPerGuest` | `BigDecimal` | `actual_consumed_per_guest` | `DECIMAL(12,6)` | Yes | `NULL` | `>= 0` |
| `wasteRatio` | `BigDecimal` | `waste_ratio` | `DECIMAL(20,4)` | Yes | `NULL` | `>= 0` |
| `unaccountedQuantity` | `BigDecimal` | `unaccounted_quantity` | `DECIMAL(12,3)` | Yes | `NULL` | Derived metric |
| `dataQualityFlags` | `List<String>` | `data_quality_flags_json` | `JSONB` | No | `'[]'::jsonb` | JSON array |
| `mlEligible` | `boolean` | `is_ml_eligible` | `BOOLEAN` | No | `FALSE` | See `chk_hcr_ml_eligible` |
| `feedbackRevision` | `Integer` | `feedback_revision` | `INTEGER` | No | `1` | `>= 1` |
| `feedbackRevisionHistory` | `List<Map<String,Object>>` | `feedback_revision_history_json` | `JSONB` | No | `'[]'::jsonb` | Audit trail |
| `feedbackSubmittedAt` | `Instant` | `feedback_submitted_at` | `TIMESTAMPTZ` | No | — | Timestamp |
| `createdAt` | `Instant` | `created_at` | `TIMESTAMPTZ` | No | `NOW()` | `@CreationTimestamp` |
| `updatedAt` | `Instant` | `updated_at` | `TIMESTAMPTZ` | No | `NOW()` | `@UpdateTimestamp` |

- **Unique:** `(event_id, dish_id)`
- **Indexes:** `idx_hcr_org_dish_date`, `idx_hcr_org_ml_eligible_date`, `idx_hcr_org_context`, `idx_hcr_prediction`

---

## B. Relationship & Cascade Summary

- All core table foreign keys use `ON DELETE RESTRICT` (no cascading deletes).
- `event_dishes` → `dishes` and `prediction_items` → `event_dishes` also use `ON UPDATE RESTRICT` to lock canonical units once referenced.
- Core entities use scalar `Long` FK columns (no JPA `@ManyToOne` graph loading) to keep queries predictable and avoid N+1 / lazy-loading issues (`spring.jpa.open-in-view=false`).
- `Organization` ↔ `User` is the only JPA association (`@OneToMany(LAZY)` / `@ManyToOne(LAZY, optional = false)`).

---

## C. Enum Reference (13 Implemented Enums)

| Enum | Allowed Values |
|---|---|
| `OrganizationType` | `RESTAURANT`, `CATERING`, `BANQUET_HALL`, `EVENT_ORGANIZER`, `OTHER` |
| `DishCategory` | `MAIN_COURSE` |
| `FoodType` | `VEG`, `NON_VEG`, `VEGAN`, `EGG` |
| `CanonicalUnit` | `KG`, `L`, `PIECE` |
| `EventStatus` | `PLANNED`, `PREDICTED`, `COMPLETED`, `CANCELLED` |
| `EventType` | `WEDDING`, `CORPORATE`, `HOSTEL_MEAL`, `BANQUET`, `FESTIVAL`, `BIRTHDAY`, `CATERING`, `OTHER` |
| `MealType` | `BREAKFAST`, `LUNCH`, `DINNER`, `SNACKS`, `BRUNCH`, `OTHER` |
| `ServingStyle` | `BUFFET`, `PLATED`, `FAMILY_STYLE`, `COUNTER`, `OTHER` |
| `DishServingStatus` | `PLANNED`, `SERVED`, `REMOVED`, `NEVER_SERVED` |
| `PredictionStatus` | `SUCCESS`, `FAILED` |
| `PredictionBasis` | `HISTORY_BASED`, `PARTIAL_HISTORY`, `COLD_START` |
| `ConfidenceLevel` | `LOW`, `MEDIUM`, `HIGH` |
| `FeatureSource` | `PREDICTION_SNAPSHOT`, `EVENT_AT_FEEDBACK` |

---

## D. Entity Relationship Diagram

```mermaid
erDiagram
    organizations ||--o{ users : "has"
    organizations ||--o{ dishes : "owns"
    organizations ||--o{ events : "owns"
    events ||--o{ event_dishes : "contains"
    dishes ||--o{ event_dishes : "referenced by"
    events ||--o{ predictions : "has versions"
    predictions ||--o{ prediction_items : "contains"
    event_dishes ||--o{ prediction_items : "predicted by"
    events ||--o| predictions : "feedback_prediction_id"
    events ||--o{ historical_consumption_records : "produces"
    event_dishes ||--o| historical_consumption_records : "summarized in"
    prediction_items ||--o| historical_consumption_records : "lineage"
```

---

## E. Business Data Rules

1. **One User → One Organization:** Every user belongs to exactly one organization; one organization can have multiple users.
2. **Organization-Scoped Records:** Every core record carries `organization_id` and is isolated by both service queries and composite database FKs.
3. **Main Course Tracking Only:** Only `MAIN_COURSE` dishes are stored in `dishes` and `event_dishes`.
4. **Other Categories via Counts:** Starters, desserts, beverages, salads, accompaniments, and other categories are tracked as integer counts in `planned_menu_snapshot_json` / `actual_menu_snapshot_json` (`OtherCategoryCountsDto`).
5. **Predicted vs. Actual Separation:** `prediction_items.estimated_consumption` is never overwritten by feedback; `historical_consumption_records` keeps `predicted_consumption_qty` and `actual_consumed_quantity` separate.
6. **Distinct Quantity Fields:** `prepared_quantity`, `actual_consumed_quantity`, `leftover_quantity`, and `unaccounted_quantity` are stored separately.
7. **Historical Record Creation:** Upserted during `PUT /api/events/{eventId}/feedback`, one row per `(event_id, dish_id)`.
8. **ML Eligibility Rules (`chk_hcr_ml_eligible`):** A record can have `is_ml_eligible = TRUE` only when `serving_status = 'SERVED'`, `added_after_prediction = FALSE`, `features_verified_pre_event = TRUE`, `actual_consumed_quantity IS NOT NULL`, `actual_guest_count > 0`, and `actual_menu_snapshot_json IS NOT NULL`.
