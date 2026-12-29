# FoodWise Backend — Operations & Troubleshooting

## 1. Logging & Monitoring

- **Implemented:** Standard SLF4J logging (`GlobalExceptionHandler` logs lock contention, integrity violations, and unexpected exceptions) and Spring Boot Actuator (`GET /actuator/health`, `GET /actuator/info`, with `show-details=never`).
- **Not Implemented:** Metrics scraping, centralized/structured JSON log shipping, or alerting.

---

## 2. Failure Scenarios & Troubleshooting

| Symptom | Cause | Code / Signal | Action |
|---|---|---|---|
| Startup fails: `JWT secret must be configured` | `JWT_SECRET` unset or `< 32` bytes | `JwtService` constructor | Set a 32+ byte `JWT_SECRET` |
| Startup fails: schema validation error | Live DB schema out of sync with JPA entities | Hibernate `ddl-auto=validate` | Verify `v1.3.2_core_module.sql` was applied |
| `409 PREDICTION_CONTENTION` | Row lock timeout on concurrent update | `Retry-After: 2` header | Retry client request after 2 seconds |
| `409 PREDICTION_WRITE_CONFLICT` | Concurrent prediction insert (`uq_predictions_one_latest` / `uq_predictions_event_version`) | `GlobalExceptionHandler` | Read `GET /api/events/{eventId}/predictions/latest` |
| `409 LINEAGE_LOCKED` | Attempt to change `feedback_prediction_id` after feedback submission | `trg_events_lineage_lock` (`SQLSTATE 23514`) | Do not modify locked prediction lineage |
| `409 DEFAULT_UNIT_LOCKED` | Attempt to change `defaultUnit` of a dish referenced by an event | `fk_ed_dish_org_unit` (`SQLSTATE 23503`) | Create a new dish with the desired unit |
| `AI_PROVIDER_FAILED` | Gemini API timeout, quota, or invalid API key | `CoreErrorCodes.AI_PROVIDER_FAILED` | Check `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_TIMEOUT_MS` |
| `AI_RESPONSE_INVALID` | Gemini output failed `GeminiResponseValidator` checks | `CoreErrorCodes.AI_RESPONSE_INVALID` | Retry prediction; inspect prompt/model response logs |

---

## 3. Connection Pooling & Backups

- **Connection Pool:** Uses Spring Boot's default HikariCP settings (no custom pool properties in `application.properties`).
- **Backups & Recovery:** Not configured inside the application; configure automated TiDB Cloud Starter backups and test restore procedures before production traffic.
