# FoodWise Backend — Production Documentation

**Status:** Verified E2E core workflow (TiDB Cloud Starter + Google Gemini via Spring AI `ChatClient`)  
**Architecture Version:** v1.3.2  
**Authoritative Source:** Java source code in `backend/src/main/java` and DDL in [v1.3.2_core_module.sql](../../backend/src/main/resources/db/schema/v1.3.2_core_module.sql)

---

## 1. Product Overview

FoodWise is a multi-tenant catering and hospitality food demand prediction backend. Organizations register accounts, maintain a Main Course dish catalog, create meal events, generate AI-powered per-dish consumption predictions via Google Gemini (through native Spring AI `ChatClient`), submit post-event feedback, and accumulate ML-ready historical consumption records that feed future predictions.

---

## 2. Backend Technology Stack

| Layer | Technology / Version |
|---|---|
| Language | Java `21` |
| Framework | Spring Boot `4.2.1` |
| Web / Validation | Spring WebMVC, Jakarta Validation |
| Persistence | Spring Data JPA / Hibernate ORM `7.4.18.Final` (`ddl-auto=validate`) |
| Database | TiDB Cloud Starter (PostgreSQL 17.0 compatible, JDBC `org.postgresql:postgresql`) |
| Security | Spring Security, stateless HS256 JWT (`io.jsonwebtoken:jjwt` `0.12.7`), BCrypt |
| AI Integration | Spring AI `2.1.0` (`spring-ai-starter-model-google-genai`), native `ChatClient`, default model `gemini-3.5-flash-lite` |
| Build Tool | Maven (`./mvnw`) |

---

## 3. Verified Core Workflow

```text
Registration → Authentication (JWT) → Dish Management → Event Creation
  → Attach Event Dishes → Prediction (Gemini via ChatClient)
  → Post-Event Feedback → Historical Consumption Records
  → History-Based Prediction
```

Verified live against TiDB Cloud Starter (PostgreSQL-compatible) and the real Google Gemini API. Original evidence is preserved in:

- [FOODWISE_API_E2E_TEST_REPORT.md](../FOODWISE_API_E2E_TEST_REPORT.md)
- [FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md](../FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md)
- [FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md](../FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md)

---

## 4. Canonical Documentation Index

| Document | Purpose |
|---|---|
| [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) | Implemented modular monolith architecture, component responsibilities, data & AI flows |
| [ENTITY.md](ENTITY.md) | Complete JPA entity reference, SQL DDL mapping, 13 enums, Mermaid ER diagram, business rules |
| [API_CONTRACT.md](API_CONTRACT.md) | Complete REST API contract for all 17 implemented business endpoints (+ 2 Actuator endpoints), DTO schemas, error envelopes |
| [FRONTEND_HANDOFF.md](FRONTEND_HANDOFF.md) | Practical integration guide, execution order, error handling, and checklist for frontend engineers |
| [DATABASE.md](DATABASE.md) | TiDB Cloud Starter compatibility, schema, constraints, trigger, and initialization guide |
| [DEPLOYMENT.md](DEPLOYMENT.md) | Build, runtime, environment variables, profiles, and startup procedures |
| [SECURITY.md](SECURITY.md) | Spring Security, JWT, password hashing, tenant isolation, and remaining production gaps |
| [OPERATIONS.md](OPERATIONS.md) | Logging, troubleshooting, AI/DB failure handling, and operational recommendations |
| [PRODUCTION_READINESS_CHECKLIST.md](PRODUCTION_READINESS_CHECKLIST.md) | Evidence-based audit of production readiness items |

---

## 5. Frontend Developer Reading Order

1. [FRONTEND_HANDOFF.md](FRONTEND_HANDOFF.md) — start here for prerequisites, base URL, sequence, and checklist.
2. [API_CONTRACT.md](API_CONTRACT.md) — exact HTTP methods, paths, request/response payloads, and error codes.
3. [ENTITY.md](ENTITY.md) — exact entity fields, enums, and business data rules.
4. [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md) — high-level context on flows and AI/history lifecycle.

---

## 6. Known Limitations & Verification Boundaries

- **No OpenAPI / Swagger spec:** `springdoc-openapi` is not included in `backend/pom.xml`; [API_CONTRACT.md](API_CONTRACT.md) is the authoritative contract.
- **No refresh token, logout, or user/org management endpoints:** Only `/api/auth/register` and `/api/auth/login` exist for authentication.
- **Actuator, CORS, and Rate Limiting:** Spring Boot Actuator (`/actuator/health`, `/actuator/info` with `show-details=never`), environment-configurable CORS (`CORS_ALLOWED_ORIGINS`), and single-instance in-memory rate limiting (`RateLimitFilter`) are **implemented**. Rate limiting is not distributed across multiple replicas.
- **No Flyway / Liquibase:** Schema is managed via versioned SQL DDL ([v1.3.2_core_module.sql](../../backend/src/main/resources/db/schema/v1.3.2_core_module.sql)) with Hibernate `ddl-auto=validate`.
- **Frontend & Python ML service:** The Next.js `16.4.6` frontend in `frontend/` is implemented and integrated with the backend (Cloudflare Workers config validated locally; production deploy pending). The `ml-service/` directory remains reserved for the planned Python ML service.
