# FoodWise — API End-to-End Test Report

**Test Date:** 2026-12-29  
**Target Base URL:** `http://localhost:8080`  
**Execution Method:** Live `curl` HTTP requests against the running Spring Boot backend  
**Test Run Timestamp:** `1798505495`

---

## 1. Executive Summary

- **Total Executed Test Cases:** 40
- **PASS:** 38
- **FAIL:** 2 (`DISH-05`, `FB-02` — both caused by test-harness JSON payload mismatches, not backend defects)
- **BLOCKED:** 0
- **NOT IMPLEMENTED:** 0
- **Real Gemini Prediction via Spring AI `ChatClient`:** **VERIFIED (`PASS`)** — Both `PRED-01` (Event 1) and `PRED-03` (Event 2) returned `201 Created` with `status: "SUCCESS"`, `modelName: "gemini-3.5-flash-lite"`, `promptVersion: "v1.3"`, and structured per-dish predictions.
- **Database Persistence & Retrieval:** **VERIFIED (`PASS`)** — Created organizations, users, dishes, events, event dishes, predictions, and prediction items were persisted and retrieved consistently via subsequent `GET` requests.
- **Tenant Isolation:** **VERIFIED (`PASS`)** — Org B received `404` when attempting to read Org A's event, prediction, and feedback, and received empty lists for Org B's dishes and historical records.

---

## 2. Test Environment

- **OS:** macOS (`zsh`)
- **HTTP Client:** `curl` + `jq`
- **Backend Port:** `8080` (already running prior to test execution)
- **Database Safety:** Strictly non-destructive. Created isolated synthetic test records under two newly registered organizations (`FoodWise E2E Catering A 1798505495` and `FoodWise E2E Catering B 1798505495`). No existing records were modified or deleted.

---

## 3. Technology and Runtime Configuration

From `backend/src/main/resources/application.properties` (secrets redacted):
- **Spring Application Name:** `backend`
- **Datasource URL Default:** `jdbc:postgresql://localhost:5432/foodwise` (PostgreSQL-compatible)
- **Hibernate DDL Auto:** `validate` (`spring.jpa.hibernate.ddl-auto=${SPRING_JPA_DDL_AUTO:validate}`)
- **Open-in-View:** `false`
- **JWT Expiration:** `3600` seconds
- **Timezone:** `Asia/Kolkata`
- **History Top-K:** `7`
- **AI Timeout:** `15000` ms
- **Gemini Model:** `gemini-3.5-flash-lite` (`spring.ai.google.genai.chat.options.model`)
- **Temperature:** `0.2`
- **Response MIME Type:** `application/json`

---

## 4. CBM Context Retrieval Summary

- **Indexed Project:** `Users-cortane-Desktop-project_Full_stack-Foodwise` (branch: `feature/backend`)
- **Scale:** `1585` nodes, `5321` edges, `123` files, `16` HTTP routes
- **Key Controllers Discovered:** `AuthController`, `DishController`, `EventController`, `PredictionController`, `FeedbackController`, `HistoricalRecordController`
- **Key Services/Hotspots Discovered:** `TenantContextService.requireCurrentTenant`, `TransactionLockHelper.setLockTimeout`, `PgErrorClassifier.extractPgError`, `PredictionFacade`, `HistoricalRetrievalService`, `FeedbackService`

---

## 5. Graphify Dependency Analysis Summary

- **Graph Stats:** `921` nodes, `3032` edges, `41` communities (`85%` EXTRACTED, `15%` INFERRED, `0%` AMBIGUOUS)
- **Commit Match:** `010fc4e5cb8313d8529cb902494f092e57458348298454fde62aed99c5bd81c7` (matched HEAD prior to report creation)
- **Top God Nodes:** `HistoricalConsumptionRecord` (75 edges), `Event` (53 edges), `EventDish` (50 edges), `Dish` (44 edges), `CoreApiException` (38 edges), `Prediction` (35 edges), `CanonicalUnit` (35 edges), `Organization` (32 edges), `PredictionItem` (29 edges)

---

## 6. API Inventory and Execution Map

| Workflow | Controller | Endpoint | HTTP Method | Authentication | Required Input |
|---|---|---|---|---|---|
| Registration | `AuthController` | `/api/auth/register` | `POST` | Public | `fullName`, `email`, `password`, `organization{...}` |
| Login | `AuthController` | `/api/auth/login` | `POST` | Public | `email`, `password` |
| Create Dish | `DishController` | `/api/dishes` | `POST` | Bearer JWT | `name`, `foodType`, `defaultUnit` |
| List Dishes | `DishController` | `/api/dishes` | `GET` | Bearer JWT | Optional `active` query param |
| Update Dish | `DishController` | `/api/dishes/{id}` | `PUT` | Bearer JWT | `name`, `foodType`, `defaultUnit`, `active` |
| Create Event | `EventController` | `/api/events` | `POST` | Bearer JWT | `name`, `eventDate`, `eventType`, `mealType`, `servingStyle`, `isFestivalOrHoliday`, `expectedGuestCount`, `plannedOtherCategoryCounts` |
| Get Event | `EventController` | `/api/events/{id}` | `GET` | Bearer JWT | Path `id` |
| Add Event Dishes | `EventController` | `/api/events/{id}/dishes` | `POST` | Bearer JWT | `dishes[{dishId, plannedPortionQty, notes}]` |
| Generate Prediction | `PredictionController` | `/api/events/{eventId}/predictions` | `POST` | Bearer JWT | Path `eventId` |
| Get Latest Prediction | `PredictionController` | `/api/events/{eventId}/predictions/latest` | `GET` | Bearer JWT | Path `eventId` |
| Get Feedback | `FeedbackController` | `/api/events/{eventId}/feedback` | `GET` | Bearer JWT | Path `eventId` |
| Submit Feedback | `FeedbackController` | `/api/events/{eventId}/feedback` | `PUT` | Bearer JWT | `expectedFeedbackRevision`, optional `predictionId`, `actualGuestCount`, `actualOtherCategoryCounts`, `dishOutcomes` |
| List Historical Records | `HistoricalRecordController` | `/api/historical-records` | `GET` | Bearer JWT | Optional `mlEligibleOnly`, `requirePredictionLineage`, `dishId`, `fromDate`, `toDate`, `page`, `size` |

---

## 7. Test Account and Organization Details (Sensitive Values Masked)

| Tenant | User Email | Password | JWT | Org Name | Org Type |
|---|---|---|---|---|---|
| Org A | `foodwise.e2e.a.1798505495@example.com` | `[REDACTED]` | `[REDACTED]` | `FoodWise E2E Catering A 1798505495` | `CATERING` |
| Org B | `foodwise.e2e.b.1798505495@example.com` | `[REDACTED]` | `[REDACTED]` | `FoodWise E2E Catering B 1798505495` | `RESTAURANT` |

Org A returned `id: 2`, `organization.id: 2` on registration (`AUTH-01`).

---

## 8–18. Category-by-Category Results

### Registration, Login & JWT (`AUTH-01` – `AUTH-08`)
- `AUTH-01` `POST /api/auth/register` → `201` (2317ms) — **PASS**
- `AUTH-02` `POST /api/auth/register` (duplicate) → `409` (699ms) — **PASS**
- `AUTH-03` `POST /api/auth/register` (invalid payload) → `400` (13ms) — **PASS**
- `AUTH-04` `POST /api/auth/login` → `200` (953ms) — **PASS** (JWT obtained and redacted)
- `AUTH-05` `POST /api/auth/login` (wrong password) → `401` (791ms) — **PASS**
- `AUTH-06` `GET /api/dishes` (no JWT) → `401` (1ms) — **PASS**
- `AUTH-07` `GET /api/dishes` (invalid JWT) → `401` (17ms) — **PASS**
- `AUTH-08` `GET /api/dishes` (valid JWT) → `200` (1801ms) — **PASS**

### Dish & Master Data (`DISH-01` – `DISH-06`)
- `DISH-01` `POST /api/dishes` (`Paneer Butter Masala E2E 1798505495`, `KG`) → `201` (2373ms) — **PASS** (`id=1`)
- `DISH-02` `POST /api/dishes` (`Veg Dum Biryani E2E 1798505495`, `KG`) → `201` (2070ms) — **PASS** (`id=2`)
- `DISH-03` `GET /api/dishes` → `200` (1840ms) — **PASS**
- `DISH-04` `GET /api/dishes?active=true` → `200` (1988ms) — **PASS**
- `DISH-05` `PUT /api/dishes/1` → `400` (773ms) — **FAIL** (Test script sent `isActive` instead of `active` and omitted required `defaultUnit`)
- `DISH-06` `POST /api/dishes` (blank name) → `400` (728ms) — **PASS**

### Event API (`EVT-01` – `EVT-07`)
- `EVT-01` `POST /api/events` (Event 1, 120 guests) → `201` (1690ms) — **PASS** (`id=1`)
- `EVT-02` `GET /api/events/1` → `200` (2237ms) — **PASS**
- `EVT-03` `POST /api/events/1/dishes` → `201` (6109ms) — **PASS**
- `EVT-04` `GET /api/events/1` (with dishes) → `200` (2621ms) — **PASS**
- `EVT-05` `POST /api/events` (invalid payload) → `400` (989ms) — **PASS**
- `EVT-06` `POST /api/events` (Event 2, 140 guests) → `201` (1805ms) — **PASS** (`id=2`)
- `EVT-07` `POST /api/events/2/dishes` → `201` (6212ms) — **PASS**

### Real Gemini Predictions & Retrieval (`PRED-01` – `PRED-03`)
- `PRED-01` `POST /api/events/1/predictions` → `201` (9760ms) — **PASS**
  - Real Gemini invocation verified (`modelName: "gemini-3.5-flash-lite"`, `promptVersion: "v1.3"`, `status: "SUCCESS"`, `predictionBasis: "COLD_START"`, `historicalRecordsUsed: 0`, `overallConfidence: "MEDIUM"`).
  - Predicted items: `eventDishId=1` (`dishId=1`, `18.000 KG`), `eventDishId=2` (`dishId=2`, `30.000 KG`).
- `PRED-02` `GET /api/events/1/predictions/latest` → `200` (2383ms) — **PASS**
  - Returned exact persisted prediction matching `PRED-01`.
- `PRED-03` `POST /api/events/2/predictions` → `201` (8953ms) — **PASS**
  - Real Gemini invocation verified (`modelName: "gemini-3.5-flash-lite"`, `promptVersion: "v1.3"`, `status: "SUCCESS"`, `predictionBasis: "COLD_START"`, `historicalRecordsUsed: 0`, `overallConfidence: "LOW"`).
  - Note: Second prediction succeeded, but because `FB-02` failed with `400`, no new historical consumption record existed for Event 2 to retrieve. Direct influence of newly submitted feedback was not independently verified.

### Feedback & Historical Consumption (`FB-01` – `FB-03`, `HCR-01` – `HCR-03`)
- `FB-01` `GET /api/events/1/feedback` → `200` (1809ms) — **PASS**
- `FB-02` `PUT /api/events/1/feedback` → `400` (895ms) — **FAIL** (Test script interpolated empty `eventDishId` values, producing malformed JSON)
- `FB-03` `GET /api/events/1/feedback` → `200` (2214ms) — **PASS**
- `HCR-01` `GET /api/historical-records` → `200` (1833ms) — **PASS** (`totalElements: 0`, `content: []`)
- `HCR-02` `GET /api/historical-records?mlEligibleOnly=true&dishId=1` → `200` (1799ms) — **PASS**
- `HCR-03` `GET /api/historical-records?page=-1&size=10` → `400` (710ms) — **PASS**

### Tenant Isolation & Negative Tests (`TEN-01` – `TEN-07`, `NEG-01` – `NEG-03`)
- `TEN-01` `POST /api/auth/register` (Org B) → `201` (1645ms) — **PASS**
- `TEN-02` `POST /api/auth/login` (Org B) → `200` (873ms) — **PASS**
- `TEN-03` `GET /api/events/1` (Org B token) → `404` (1404ms) — **PASS**
- `TEN-04` `GET /api/events/1/predictions/latest` (Org B token) → `404` (2027ms) — **PASS**
- `TEN-05` `GET /api/events/1/feedback` (Org B token) → `404` (1667ms) — **PASS**
- `TEN-06` `GET /api/historical-records` (Org B token) → `200` (1745ms) — **PASS**
- `TEN-07` `GET /api/dishes` (Org B token) → `200` (1814ms) — **PASS**
- `NEG-01` `GET /api/events/99999999` → `404` (1813ms) — **PASS**
- `NEG-02` `GET /api/events/99999999/predictions/latest` → `404` (1674ms) — **PASS**
- `NEG-03` `GET /api/events/99999999/feedback` → `404` (1593ms) — **PASS**

---

## 19. Key API Request/Response Evidence (Redacted)

### `AUTH-01` — `POST /api/auth/register` (`201`)
```json
{"success":true,"message":"Account created successfully","data":{"id":2,"fullName":"E2E Tester Alpha","email":"foodwise.e2e.a.1798505495@example.com","organization":{"id":2,"organizationName":"FoodWise E2E Catering A 1798505495","organizationType":"CATERING","addressLine":"123 Test Street","city":"Bengaluru","state":"Karnataka","postalCode":"560001","country":"IN"},"createdAt":"2026-12-29T00:51:36.968194Z"},"errors":null}
```

### `DISH-05` — `PUT /api/dishes/1` (`400`)
```json
{"timestamp":"2026-12-29T00:51:51.533787Z","status":400,"code":"VALIDATION_FAILED","message":"Validation failed","details":{"fields":{"defaultUnit":"defaultUnit is required","active":"active is required"}}}
```

### `PRED-01` — `POST /api/events/1/predictions` (`201`)
```json
{"id":1,"eventId":1,"version":1,"isLatest":true,"status":"SUCCESS","stale":false,"predictionBasis":"COLD_START","historicalRecordsUsed":0,"expectedGuestCount":120,"overallConfidence":"MEDIUM","modelName":"gemini-3.5-flash-lite","promptVersion":"v1.3","generatedAt":"2026-12-29T00:52:13.568411Z","items":[{"predictionItemId":1,"eventDishId":1,"dishId":1,"estimatedConsumption":18.000,"unit":"KG","confidence":"MEDIUM","reasoning":"Cold start prediction for 120 guests with buffet service style, allocating approximately 150g per guest for Paneer Butter Masala.","assumptions":["120 expected guests","Buffet service style with standard corporate lunch appetite","Paneer Butter Masala served alongside Veg Dum Biryani"]},{"predictionItemId":2,"eventDishId":2,"dishId":2,"estimatedConsumption":30.000,"unit":"KG","confidence":"MEDIUM","reasoning":"Cold start prediction for 120 guests, allocating approximately 250g per guest for Veg Dum Biryani as a primary main course item.","assumptions":["120 expected guests","Buffet service style where biryani acts as a heavy main course","Standard corporate catering waste and consumption factors applied"]}]}
```

### `FB-02` — `PUT /api/events/1/feedback` (`400`)
```json
{"timestamp":"2026-12-29T00:52:21.076548Z","status":400,"code":"VALIDATION_FAILED","message":"Invalid request body"}
```

### `HCR-01` — `GET /api/historical-records` (`200`)
```json
{"page":0,"size":50,"totalElements":0,"content":[]}
```

### `PRED-03` — `POST /api/events/2/predictions` (`201`)
```json
{"id":2,"eventId":2,"version":1,"isLatest":true,"status":"SUCCESS","stale":false,"predictionBasis":"COLD_START","historicalRecordsUsed":0,"expectedGuestCount":140,"overallConfidence":"LOW","modelName":"gemini-3.5-flash-lite","promptVersion":"v1.3","generatedAt":"2026-12-29T00:52:42.362252Z","items":[{"predictionItemId":3,"eventDishId":3,"dishId":1,"estimatedConsumption":18.000,"unit":"KG","confidence":"LOW","reasoning":"Cold start prediction based on planned portion quantity for 140 corporate lunch guests with no prior historical data.","assumptions":["Standard corporate lunch appetite for vegetarian gravy dishes.","Buffer included in planned portion quantity."]},{"predictionItemId":4,"eventDishId":4,"dishId":2,"estimatedConsumption":30.000,"unit":"KG","confidence":"LOW","reasoning":"Cold start prediction based on planned portion quantity for veg dum biryani serving as a primary main course for 140 guests.","assumptions":["Biryani is served as a heavy main dish.","No historical data available, relying on planned quantity."]}]}
```

---

## 20. Test Results Summary

| Category | Total | PASS | FAIL | BLOCKED | NOT IMPLEMENTED |
|---|---:|---:|---:|---:|---:|
| Auth & JWT | 8 | 8 | 0 | 0 | 0 |
| Dishes & Master Data | 6 | 5 | 1 | 0 | 0 |
| Events | 7 | 7 | 0 | 0 | 0 |
| Gemini Predictions & Retrieval | 3 | 3 | 0 | 0 | 0 |
| Feedback | 3 | 2 | 1 | 0 | 0 |
| Historical Records | 3 | 3 | 0 | 0 | 0 |
| Tenant Isolation | 7 | 7 | 0 | 0 | 0 |
| Negative / Nonexistent IDs | 3 | 3 | 0 | 0 | 0 |
| **Overall** | **40** | **38** | **2** | **0** | **0** |

---

## 21. Failures and Root Cause Analysis

1. **`DISH-05` (`PUT /api/dishes/1` → `400`):** Test harness payload mismatch. `UpdateDishRequest` requires `defaultUnit` and `active`, whereas the script omitted `defaultUnit` and used `isActive`. Backend validation worked as designed.
2. **`FB-02` (`PUT /api/events/1/feedback` → `400`):** Test harness JSON extraction mismatch. `ED1_ID` / `ED2_ID` were empty because the `jq` selector did not match the response field name from `EVT-03`/`EVT-04`, producing invalid JSON (`"eventDishId": ,`). Backend rejected it cleanly with `400 VALIDATION_FAILED`.

---

## 22. Blocked / Not Implemented APIs

None within the implemented controller surface.

---

## 23. Limitations

- Because `FB-02` failed with a malformed test payload, `HCR-01` returned `totalElements: 0` and `PRED-03` ran as `COLD_START` (`historicalRecordsUsed: 0`). Direct history-informed prediction influence after feedback submission was therefore not exercised in this run.
- No destructive cleanup was performed; synthetic test records remain in Org A and Org B.

---

## 24. Recommended Next Steps

1. Re-run `DISH-05` with `defaultUnit` and `active` fields matching `UpdateDishRequest`.
2. Fix the `jq` selector for `eventDishId` in the test script and re-run `FB-02`, `HCR-01`, `HCR-02`, and `PRED-03` to confirm `historicalRecordsUsed >= 1` on the second prediction.

---

## 25. Retest Addendum — Test Harness Corrections & Feedback-to-History Verification

**Retest Date:** 2026-12-29  
**Test Organization:** Same isolated Org A (`foodwise.e2e.a.1798505495@example.com`) and Org B (`foodwise.e2e.b.1798505495@example.com`)  
**Database Environment:** Local PostgreSQL default config (`jdbc:postgresql://localhost:5432/foodwise`, `ddl-auto=validate`) — not TiDB.

### Root Cause Fixes Applied (Test Harness Only — No Backend Changes)
- **`DISH-05` → `DISH-05R`:** Added required `defaultUnit: "KG"` and replaced `isActive: true` with `active: true` to match `UpdateDishRequest`.
- **`FB-02` → `FB-02R`:** Fixed `jq` extraction from `.added[0].eventDishId` / `.added[1].eventDishId` (matching `EVT-03.resp.json`) and validated JSON with `jq empty` before sending.

### Retest Results Table

| TC ID | Method | Endpoint | HTTP Status | Latency (ms) | Result | Summary |
|---|---|---|---:|---:|---|---|
| `DISH-05R` | `PUT` | `/api/dishes/1` | `200` | `2842` | **PASS** | Dish 1 updated with `defaultUnit: "KG"`, `active: true` |
| `FB-02R` | `PUT` | `/api/events/1/feedback` | `200` | `10009` | **PASS** | Event 1 feedback committed (`status: "COMPLETED"`, `feedbackRevision: 1`) |
| `FB-03R` | `GET` | `/api/events/1/feedback` | `200` | `2043` | **PASS** | Persisted feedback retrieved |
| `HCR-01R` | `GET` | `/api/historical-records` | `200` | `3051` | **PASS** | `totalElements: 2` (Dish 1 & Dish 2 records created for Org A) |
| `HCR-02R` | `GET` | `/api/historical-records?mlEligibleOnly=true&dishId=1` | `200` | `1851` | **PASS** | Correctly filtered (`isMlEligible: false` because `featuresVerifiedPreEvent: false`) |
| `TEN-06R` | `GET` | `/api/historical-records` | `200` | `2221` | **PASS** | Org B still sees `totalElements: 0` |
| `PRED-02R` | `GET` | `/api/events/1/predictions/latest` | `200` | `2959` | **PASS** | Event 1 predicted values remained unchanged (`18.000 KG`, `30.000 KG`) |
| `EVT-08R` | `POST` | `/api/events` | `201` | `1581` | **PASS** | Event 3 created (`eventDate: "2026-12-28"`, 140 guests) |
| `EVT-09R` | `POST` | `/api/events/3/dishes` | `201` | `6202` | **PASS** | Added Dish 1 & Dish 2 to Event 3 |
| `PRED-04R` | `POST` | `/api/events/3/predictions` | `201` | `9082` | **PASS** | **History-based Gemini prediction verified!** `predictionBasis: "HISTORY_BASED"`, `historicalRecordsUsed: 2` |

### Key Retest Evidence

#### `DISH-05R` — `PUT /api/dishes/1` (`200`)
```json
{"id":1,"name":"Paneer Butter Masala E2E 1798505495","category":"MAIN_COURSE","foodType":"VEG","tasteTags":["rich","creamy","tomato"],"defaultUnit":"KG","standardPortionQty":0.160,"description":"Updated E2E test description","active":true}
```

#### `HCR-01R` — Historical Consumption Records Created (`200`, `totalElements: 2`)
- **Record 1 (`dishId=1`, `eventDishId=1`):** `predictedConsumptionQty: 18.000`, `preparedQuantity: 19.000`, `actualConsumedQuantity: 16.500`, `leftoverQuantity: 2.200`, `unaccountedQuantity: 0.300`, `actualConsumedPerGuest: 0.143478`, `wasteRatio: 0.1158`, `isMlEligible: false`
- **Record 2 (`dishId=2`, `eventDishId=2`):** `predictedConsumptionQty: 30.000`, `preparedQuantity: 30.000`, `actualConsumedQuantity: 27.500`, `leftoverQuantity: 2.100`, `unaccountedQuantity: 0.400`, `actualConsumedPerGuest: 0.239130`, `wasteRatio: 0.0700`, `isMlEligible: false`

#### `PRED-04R` — `POST /api/events/3/predictions` (`201`)
```json
{"id":3,"eventId":3,"version":1,"isLatest":true,"status":"SUCCESS","stale":false,"predictionBasis":"HISTORY_BASED","historicalRecordsUsed":2,"expectedGuestCount":140,"overallConfidence":"MEDIUM","modelName":"gemini-3.5-flash-lite","promptVersion":"v1.3","generatedAt":"2026-12-29T00:58:19.369893Z","items":[{"predictionItemId":5,"eventDishId":5,"dishId":1,"estimatedConsumption":20.090,"unit":"KG","confidence":"MEDIUM","reasoning":"Estimated consumption based on historical average consumption per guest (0.143478 KG) multiplied by the expected guest count (140).","assumptions":["Guest attendance will match the expected count of 140.","Consumption patterns will remain consistent with the previous corporate lunch event."]},{"predictionItemId":6,"eventDishId":6,"dishId":2,"estimatedConsumption":33.480,"unit":"KG","confidence":"MEDIUM","reasoning":"Estimated consumption based on historical average consumption per guest (0.239130 KG) multiplied by the expected guest count (140).","assumptions":["Guest attendance will match the expected count of 140.","Consumption patterns will remain consistent with the previous corporate lunch event."]}]}
```

### Updated Overall Counts (Original 40 + Retest 10)
- **Original Run:** `40` total — `38` PASS, `2` FAIL (`DISH-05`, `FB-02` — test-harness payload mismatches)
- **Retest Run:** `10` total — `10` PASS, `0` FAIL
- **Combined Executions:** `50` total — `48` PASS, `2` FAIL (original harness issues, both resolved on retest), `0` BLOCKED, `0` NOT IMPLEMENTED

---

## 26. Actual Database Identity Verification

> **Correction Notice:** Earlier notes in this report referenced the fallback default `jdbc:postgresql://localhost:5432/foodwise` in `backend/src/main/resources/application.properties`. Live inspection of the running backend process and a read-only SQL query conclusively establish that the application is connected to **TiDB Cloud Starter (PostgreSQL-compatible)**, not local PostgreSQL.

- **Verified Database:** **TiDB Cloud Starter (PostgreSQL-compatible)**
- **Handled All 50 API E2E Test Executions:** **Yes** (no restart or config change occurred during or after testing).

### Verification Evidence (Credentials Redacted)
1. **Listening Process (`lsof -nP -iTCP:8080 -sTCP:LISTEN`):** Java backend `PID 46746` listening on `*:8080`.
2. **Established DB Connections (`lsof -nP -p 46746 -iTCP -sTCP:ESTABLISHED`):** 10 established HikariCP TCP connections to `52.2.183.183:5432` (none to `127.0.0.1:5432`).
3. **DNS Resolution (`dig +short`):** Configured `SPRING_DATASOURCE_URL` host (`1uc3m3ivxlk5dz3j.gateway01.us-east-1.prod.aws.pg.tidbcloud.com`) resolved via `pg.aws-use1-000.prod.db9.io.` / AWS ELB to **`52.2.183.183`**.
4. **Read-Only JDBC Metadata & SQL Query (`SELECT version(), current_database()`):**
   - `DB_PRODUCT_NAME`: `PostgreSQL`
   - `DB_PRODUCT_VERSION`: `17.0`
   - `DRIVER_NAME`: `PostgreSQL JDBC Driver`
   - `DRIVER_VERSION`: `42.7.15`
   - `SQL_VERSION`: **`PostgreSQL 17.0 (TiDB Cloud Starter with PostgreSQL compatibility. 20261220-cd40ca5)`**
   - `CURRENT_DATABASE`: **`foodwise`**


