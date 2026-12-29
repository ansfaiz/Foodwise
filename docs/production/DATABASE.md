# FoodWise Backend — Database Guide

## 1. Database Identity

- **Platform:** TiDB Cloud Starter (PostgreSQL-compatible public preview)
- **Verified Server Identity:** `PostgreSQL 17.0 (TiDB Cloud Starter with PostgreSQL compatibility. 20261220-cd40ca5)`
- **Driver:** `org.postgresql:postgresql` (compile scope in `backend/pom.xml`, tested with `42.7.15`)
- **ORM:** Hibernate ORM `7.4.18.Final` (`PostgreSQLDialect`), `spring.jpa.hibernate.ddl-auto=${SPRING_JPA_DDL_AUTO:validate}`, `spring.jpa.open-in-view=false`
- **Important:** Do **not** assume this is ordinary local PostgreSQL. Two TiDB-specific behaviors were discovered and adapted (see Section 5).

---

## 2. Schema Inventory (8 Tables)

| Table | Source | Key Constraints / Indexes |
|---|---|---|
| `organizations` | Pre-existing auth table | Identity PK |
| `users` | Pre-existing auth table | Identity PK, FK → `organizations(id)`, unique `email` |
| `dishes` | [v1.3.2_core_module.sql](../../backend/src/main/resources/db/schema/v1.3.2_core_module.sql) | Unique `(organization_id, normalized_name)`, `category = 'MAIN_COURSE'`, `idx_dishes_org_active` |
| `events` | [v1.3.2_core_module.sql](../../backend/src/main/resources/db/schema/v1.3.2_core_module.sql) | Circular FK `fk_events_feedback_prediction`, `chk_events_completed`, trigger `trg_events_lineage_lock` |
| `event_dishes` | [v1.3.2_core_module.sql](../../backend/src/main/resources/db/schema/v1.3.2_core_module.sql) | Unique `(event_id, dish_id)`, composite FKs with `ON UPDATE RESTRICT` |
| `predictions` | [v1.3.2_core_module.sql](../../backend/src/main/resources/db/schema/v1.3.2_core_module.sql) | Unique `(event_id, version)`, partial unique index `uq_predictions_one_latest` |
| `prediction_items` | [v1.3.2_core_module.sql](../../backend/src/main/resources/db/schema/v1.3.2_core_module.sql) | Unique `(prediction_id, dish_id)`, 5-column composite FK to `event_dishes` |
| `historical_consumption_records` | [v1.3.2_core_module.sql](../../backend/src/main/resources/db/schema/v1.3.2_core_module.sql) | Unique `(event_id, dish_id)`, 19 `CHECK` constraints, 4 indexes |

See [ENTITY.md](ENTITY.md) for column-level details.

---

## 3. Trigger Behavior

`trg_events_lineage_lock` (`BEFORE UPDATE ON events`):
- Function: `enforce_event_lineage_lock()`
- Once `OLD.feedback_revision > 0`, blocks any change to `feedback_prediction_id` or decrement of `feedback_revision`.
- Raises `SQLSTATE '23514'` (numeric SQLSTATE required for TiDB compatibility).

---

## 4. DDL Source & Hibernate Validation

- **DDL File:** `backend/src/main/resources/db/schema/v1.3.2_core_module.sql`
- **No Flyway / Liquibase:** Migrations are applied manually via SQL client.
- **Startup Verification:** `spring.jpa.hibernate.ddl-auto=validate` checks all 8 entities against the live schema on startup without altering tables.

---

## 5. TiDB Cloud Starter Compatibility Adaptations

From [FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md](../FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md):

1. **Numeric SQLSTATE in PL/pgSQL:** TiDB rejects `USING ERRCODE = 'check_violation'` with `SQLSTATE 42704`. The v1.3.2 DDL uses `USING ERRCODE = '23514'`, which works as expected.
2. **Constraint Name Extraction:** `PSQLException.getServerErrorMessage().getConstraint()` returns `null` on TiDB PG-compatible errors. `PgErrorClassifier` parses the double-quoted constraint name from the error message string instead.

---

## 6. Safe Initialization & Verification

1. Confirm `organizations` and `users` tables exist in the target database.
2. Execute `backend/src/main/resources/db/schema/v1.3.2_core_module.sql` (19 statements) against the target database.
3. Start the backend with `SPRING_JPA_DDL_AUTO=validate` (the default) and confirm startup succeeds with zero schema validation errors.
4. Never commit credentials or connection strings containing passwords.
