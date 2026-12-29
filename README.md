# FoodWise — Retrieval-Augmented AI Food Consumption Forecasting Platform

FoodWise is a multi-tenant, AI-powered food consumption forecasting platform designed to reduce food waste in catering and hospitality operations, including restaurants, catering services, banquet halls, and institutional kitchens.

The platform uses a retrieval-augmented AI forecasting approach, combining upcoming event information with organization-specific historical consumption data to generate contextual, dish-wise food consumption estimates.

It also incorporates a feedback-driven data accumulation mechanism that continuously builds historical consumption records, creating a foundation for future proprietary machine learning models.

---

## Key Capabilities

- **Organization-Based Data Isolation** — Every core record is scoped by `organization_id` at both the query and database foreign-key layers.
- **Authentication & Authorization** — Stateless HS256 JWT authentication with BCrypt password hashing; tenant identity is derived strictly from the authenticated user rather than trusted from client requests.
- **Dish & Menu Management** — Organization-scoped Main Course dish catalog with canonical units (`KG`, `L`, `PIECE`) and category-wise counts for non-main-course items.
- **Event & Meal Management** — Full lifecycle management for events (`PLANNED`, `PREDICTED`, `COMPLETED`, `CANCELLED`) and attached event dishes.
- **Retrieval-Augmented AI Forecasting** — Context-aware, structured, versioned dish-level consumption estimates generated using relevant organizational historical records and an AI inference layer.
- **Historical Context Retrieval** — Organization-scoped retrieval of past consumption records to enrich upcoming event predictions.
- **Feedback-Driven Data Accumulation** — Post-event actual consumption records maintained separately from predictions for future forecasting improvements and proprietary ML development.
- **Operational Hardening** — Environment-configurable CORS, Spring Boot Actuator health monitoring (`/actuator/health`), in-memory per-instance rate limiting, non-root Docker runtime, and GitHub Actions CI/CD.

---

## AI-Powered Forecasting Architecture

FoodWise uses a **retrieval-augmented AI forecasting approach** to estimate food consumption for upcoming events. Instead of generating predictions from event details alone, the backend retrieves organization-specific historical consumption records from TiDB and combines them with upcoming event information before invoking the AI inference layer.

### How the Workflow Works

1. An authenticated organization creates an event with meal details, expected guest count, category counts, and Main Course dishes.
2. **Historical Context Retrieval:** The backend retrieves relevant past consumption records scoped to the organization (up to `APP_HISTORY_TOP_K`, default `7`).
3. **Context Augmentation:** Upcoming event information, menu snapshot, and retrieved historical records are combined into an enriched prediction context.
4. **AI Inference:** The AI inference layer processes the context and generates structured, dish-wise consumption estimates.
5. **Prediction Validation & Persistence:** The backend validates the response and stores a versioned `Prediction` and `PredictionItem` set.
6. **Feedback-Driven Data Accumulation:** After the event, actual consumption feedback is stored separately from predictions, and `HistoricalConsumptionRecord` rows are created/upserted for future retrieval.

> **Implementation Note:** Historical consumption data is explicitly retrieved from TiDB and supplied as contextual information during each prediction request. The current AI inference model does **not** automatically train, update its weights, or learn from database feedback.
>
> **Architecture Note:** FoodWise uses **structured historical data retrieval and context augmentation** from TiDB—not vector databases, embeddings, or semantic document search.

```mermaid
flowchart LR
    A["Register / Login"] --> B["Manage Dishes"]
    B --> C["Create Event"]
    C --> D["Retrieve Organization History"]
    D --> E["Build Prediction Context"]
    E --> F["AI Inference Layer"]
    F --> G["Validate & Store Prediction"]
    G -. "After event completes" .-> H["Post-Event Feedback"]
    H --> I["Historical Records in TiDB"]
    I -.-> D
    I -. "Future: curated training dataset" .-> J["Dataset Preparation"]
    J -. "Planned" .-> K["Proprietary ML Model"]
    K -. "After validation" .-> F
```

### AI Evolution Roadmap

- **Stage 1 — Retrieval-Augmented AI Forecasting (Implemented):** Organization-specific historical retrieval, context augmentation, structured AI-powered consumption prediction, validation, and persistence.
- **Stage 2 — Historical Data Accumulation (Implemented / Ongoing):** Post-event feedback collection, historical record creation/upsert, and historical context retrieval for subsequent predictions are **implemented**. Dataset curation, quality assessment, feature engineering, and a proprietary ML training pipeline are **planned**.
- **Stage 3 — Proprietary Machine Learning Model (Planned / Not Yet Implemented):** Train and evaluate a dedicated forecasting model on accumulated, quality-checked data (planned Python/FastAPI ML service) and integrate it only after outperforming or complementing the current baseline.

---

## Important Business Rules

- **Main Course Tracking Only:** Individual dish identities are tracked only for `MAIN_COURSE` items.
- **Category-Wise Counts for Other Items:** Starters, desserts, beverages, salads, accompaniments, and other categories are tracked as integer counts.
- **Separation of Predicted vs. Actual Data:** Predicted quantities are never overwritten by post-event feedback.
- **Distinct Quantity Fields:** `prepared_quantity`, `actual_consumed_quantity`, `leftover_quantity`, and `unaccounted_quantity` are stored separately.
- **Organization Isolation:** All core queries and composite foreign keys enforce same-organization ownership; cross-organization IDs return `404 Not Found`.
- **Server-Derived Tenant Identity:** `organizationId` is resolved from the authenticated JWT user ID via the database, never from client request bodies.

---

## Technology Stack

| Layer | Technology | Role |
|---|---|---|
| Language | Java `21` | Backend runtime |
| Framework | Spring Boot `4.2.1` | WebMVC, configuration, Actuator |
| Security | Spring Security, `jjwt` `0.12.7`, BCrypt | Stateless HS256 JWT authentication, CORS |
| Persistence | Spring Data JPA, Hibernate `7.4.18.Final` | ORM with `ddl-auto=validate` |
| Database | TiDB Cloud Starter (PG `17.0` compatible) | Primary relational database |
| JDBC Driver | `org.postgresql:postgresql` | PostgreSQL-compatible connectivity |
| AI Orchestration | Spring AI `2.1.0` (`ChatClient`) | AI inference integration |
| AI Inference Provider | Google Gemini | Current AI inference provider |
| AI Model | `gemini-3.5-flash-lite` | Verified prediction model |
| Historical Data Retrieval | TiDB Cloud Starter | Organization-scoped structured historical context |
| Build Tool | Maven (`backend/mvnw`) | Build & dependency management |
| Containerization | Docker (multi-stage, non-root) | Render Web Service packaging |
| CI/CD | GitHub Actions | Test, Docker build, Render Deploy Hook |

---

## System Architecture

FoodWise is implemented as a single modular Spring Boot monolith (`com.foodwise.backend`).

```mermaid
flowchart TD
    Client["Client / Frontend"] --> Sec["Security (JWT + CORS + Rate Limit)"]
    Sec --> Ctrl["REST Controllers (6)"]
    Ctrl --> PF["PredictionFacade"]
    PF --> HCR["Historical Context Retrieval"]
    HCR --> Repo["JPA Repositories (8)"]
    Repo --> DB[("TiDB Cloud Starter")]
    HCR --> Ctx["Context Augmentation"]
    Ctx --> AI["AI Inference Layer (Spring AI ChatClient)"]
    AI --> Val["Response Validation"]
    Val --> Persist["Prediction Persistence"]
    Persist --> DB
    Ctrl --> FB["Post-Event Feedback Service"]
    FB --> Upsert["Historical Record Upsert"]
    Upsert --> DB
```

For full component details and sequence diagrams, see [docs/production/SYSTEM_ARCHITECTURE.md](docs/production/SYSTEM_ARCHITECTURE.md).

---

## Repository Structure

```text
Foodwise/
├── .github/workflows/
│   ├── backend-cicd.yml          # GitHub Actions CI/CD (test, Docker build, Render hook)
│   └── frontend-cicd.yml         # GitHub Actions CI/CD (typecheck, lint, OpenNext, Cloudflare Workers)
├── backend/
│   ├── Dockerfile                # Multi-stage Java 21 build (non-root runtime user)
│   ├── .dockerignore
│   ├── mvnw / mvnw.cmd           # Maven Wrapper
│   ├── pom.xml                   # Dependencies & build config
│   └── src/
│       ├── main/java/com/foodwise/backend/
│       └── main/resources/
│           ├── application.properties
│           └── db/schema/v1.3.2_core_module.sql
├── docs/
│   ├── production/               # Canonical production & handoff docs
│   ├── archive/                  # Superseded architecture & planning docs
│   ├── FOODWISE_API_E2E_TEST_REPORT.md
│   ├── FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md
│   ├── FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md
│   └── DEVELOPER_TOOLS_SETUP.md
├── frontend/                     # Next.js 16 App Router frontend (Cloudflare Workers via OpenNext)
├── ml-service/                   # Reserved for future ML service
└── README.md
```

---

## Prerequisites

- **Java 21** (JDK)
- **Git**
- **TiDB Cloud Starter** database credentials (PostgreSQL-compatible endpoint)
- **Google Gemini API key** (required for generating predictions)
- **Docker** (optional, for local container builds and verification)

---

## Local Backend Setup

1. Clone the repository and navigate to `backend/`:
   ```bash
   git clone <repository-url>
   cd Foodwise/backend
   ```
2. Export the required environment variables in your shell or IDE Run Configuration. *(Spring Boot does not automatically load a plain `.env` file when running `./mvnw spring-boot:run`; Docker can load `backend/.env` via `--env-file`.)*
3. Run the offline test suite (uses H2; does not touch live TiDB or Gemini):
   ```bash
   ./mvnw test
   ```
4. Start the Spring Boot application:
   ```bash
   ./mvnw spring-boot:run
   ```
5. Verify the health endpoint:
   ```bash
   curl -i http://localhost:8080/actuator/health
   ```
   Expected: `HTTP/1.1 200` with `{"groups":["liveness","readiness"],"status":"UP"}`.

---

## Environment Configuration

Local development uses `.env` (gitignored); production environment variables are configured in Render.

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `JWT_SECRET` | **Yes** | *(none — min 32 bytes)* | HS256 JWT signing secret |
| `SPRING_DATASOURCE_URL` | **Yes** (prod) | `jdbc:postgresql://localhost:5432/foodwise` | TiDB Cloud JDBC URL (`sslmode=require`) |
| `SPRING_DATASOURCE_USERNAME` | **Yes** (prod) | `foodwise` | Database username |
| `SPRING_DATASOURCE_PASSWORD` | **Yes** (prod) | *(empty)* | Database password |
| `GEMINI_API_KEY` | **Yes** (predictions) | *(empty)* | Google Gemini API key |
| `GEMINI_MODEL` | Optional | `gemini-3.5-flash-lite` | Gemini model name |
| `GEMINI_TIMEOUT_MS` | Optional | `15000` | AI request timeout (ms) |
| `JWT_EXPIRATION_SECONDS` | Optional | `3600` | JWT TTL in seconds |
| `APP_TIMEZONE` | Optional | `Asia/Kolkata` | Application timezone |
| `APP_HISTORY_TOP_K` | Optional | `7` | Max historical records retrieved for context |
| `SPRING_JPA_DDL_AUTO` | Optional | `validate` | Hibernate schema validation mode |
| `PORT` | Optional | `8080` | HTTP server port (set by Render) |
| `CORS_ALLOWED_ORIGINS` | Optional | `http://localhost:5173` | Comma-separated allowed frontend origins |
| `RATE_LIMIT_ENABLED` | Optional | `true` | Enable in-memory rate limiting |
| `RATE_LIMIT_LOGIN_PER_MINUTE` | Optional | `5` | Login limit per IP/minute |
| `RATE_LIMIT_REGISTER_PER_MINUTE` | Optional | `5` | Register limit per IP/minute |
| `RATE_LIMIT_PREDICTION_PER_MINUTE` | Optional | `5` | Prediction limit per user/minute |
| `RATE_LIMIT_DEFAULT_PER_MINUTE` | Optional | `100` | Default business API limit per user/minute |
| `RATE_LIMIT_MAX_BUCKETS` | Optional | `10000` | Max bounded in-memory rate-limit buckets |

---

## Docker Setup

The multi-stage [backend/Dockerfile](backend/Dockerfile) builds the Spring Boot JAR with Java 21 and runs it as a non-root user (`foodwise`) on `eclipse-temurin:21-jre-alpine`, listening on `0.0.0.0` using the `PORT` environment variable (`8080` default).

Run the following commands from the **repository root** (build context is `backend/`, and `--env-file` points to `backend/.env`):

```bash
docker build -t foodwise-backend:local backend/

docker run --rm -p 8080:8080 \
  --env-file backend/.env \
  -e CORS_ALLOWED_ORIGINS="http://localhost:5173" \
  foodwise-backend:local

curl -i http://localhost:8080/actuator/health
```

---

## API Overview

Full request/response schemas, validation rules, and error codes are documented in [docs/production/API_CONTRACT.md](docs/production/API_CONTRACT.md).

| Module | Base Path | Auth | Purpose |
|---|---|---|---|
| Authentication | `/api/auth/register`, `/api/auth/login` | Public | Register org + user; obtain Bearer JWT |
| Dish Management | `/api/dishes` | Bearer JWT | Create, list, and update Main Course dishes |
| Event Management | `/api/events` | Bearer JWT | Create, get, update, cancel events; attach/remove dishes |
| Prediction | `/api/events/{eventId}/predictions` | Bearer JWT | Generate versioned Gemini prediction; get latest |
| Feedback | `/api/events/{eventId}/feedback` | Bearer JWT | Get and submit/revise post-event feedback |
| Historical Records | `/api/historical-records` | Bearer JWT | Paginated search over org historical records |
| Health Monitoring | `/actuator/health`, `/actuator/info` | Public | Render health probes (`show-details=never`) |

---

## Database Overview

FoodWise runs on **TiDB Cloud Starter** via its PostgreSQL-compatible endpoint (`org.postgresql:postgresql`). Hibernate uses `ddl-auto=validate` against the versioned SQL DDL in [backend/src/main/resources/db/schema/v1.3.2_core_module.sql](backend/src/main/resources/db/schema/v1.3.2_core_module.sql).

Core tables: `organizations`, `users`, `dishes`, `events`, `event_dishes`, `predictions`, `prediction_items`, and `historical_consumption_records`. See [docs/production/DATABASE.md](docs/production/DATABASE.md), [docs/production/ENTITY.md](docs/production/ENTITY.md), and [docs/FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md](docs/FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md) for details.

---

## Security & Operational Considerations

- **JWT Authentication:** Stateless HS256 tokens (`sub`, `iat`, `exp`); minimum 256-bit secret enforced at startup.
- **Tenant Isolation:** Server-derived `organizationId` with composite database foreign keys.
- **CORS:** Explicit comma-separated origin allowlist (`allowCredentials=false`); preflight `OPTIONS` permitted.
- **Rate Limiting:** Thread-safe in-memory fixed-window limiter returning `429` with `Retry-After`. *Limitations:* per JVM instance and resets on restart (not distributed across replicas). Auth endpoints (`login`/`register`) key by `request.getRemoteAddr()`, so actual client-IP behavior behind Render's reverse proxy should be verified after deployment (do not blindly trust arbitrary `X-Forwarded-For` headers).
- **Actuator Safety:** Only `health` and `info` are exposed, with `show-details=never`.
- **Container Security:** Runs as non-root user `foodwise`; `.env` files are excluded via `.dockerignore` and `.gitignore`.

See [docs/production/SECURITY.md](docs/production/SECURITY.md) and [docs/production/OPERATIONS.md](docs/production/OPERATIONS.md).

---

## Testing & Verification

| Verification | Type | Result | Report |
|---|---|---|---|
| Maven test suite (`./mvnw test`) | Automated (H2) | `42` run, `0` failed, `0` errors, `2` skipped | [Implementation Report](docs/FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md) |
| Deployment hardening tests (CORS, Actuator, rate limits) | Automated (H2) | `6 / 6` passed | [Implementation Report](docs/FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md) |
| Live API E2E workflow (incl. real Gemini) | Live integration | Initial: `38 / 40` passed (`2` test-harness payload mismatches); focused retest: `10 / 10` passed | [E2E Test Report](docs/FOODWISE_API_E2E_TEST_REPORT.md) |
| TiDB Cloud Starter compatibility | Live DB test | `21 / 21` DDL passed; 2 adaptations applied in v1.3.2 | [TiDB Report](docs/FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md) |
| Docker build & runtime (against TiDB) | Manual local | Built (`239MB`), started in `14.179s`, health `200 UP`, CORS & `401` verified | [Implementation Report](docs/FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md) |

---

## CI/CD & Deployment

Workflow: [.github/workflows/backend-cicd.yml](.github/workflows/backend-cicd.yml)

```text
Push to main (backend/**) → CI (Maven tests + Docker build) → Render Deploy Hook (POST) → Render Deployment
```

- **Production branch:** `main` (pull requests run CI only and never trigger deployment).
- **Required GitHub secret:** `RENDER_DEPLOY_HOOK_URL` (no DB, JWT, or Gemini secrets are stored in GitHub Actions).
- **Render setup:** Keep **Auto-Deploy** disabled; Render builds the Docker image, injects production environment variables, and probes `/actuator/health`.
- **Current status:** CI/CD workflow is implemented and YAML-validated; manual secret setup and first automated Render deployment are **pending**.

See [docs/production/DEPLOYMENT.md](docs/production/DEPLOYMENT.md) for full instructions.

---

## Frontend Integration

The FoodWise web frontend in `frontend/` is implemented with **Next.js `16.4.6`** (App Router), **React `19`**, **TypeScript `5.7.3`**, and **Tailwind CSS `4.3.3`**, communicating with the Spring Boot backend via `NEXT_PUBLIC_API_BASE_URL`.

- **Routes:** `/`, `/auth`, `/dashboard`, `/dishes`, `/events/new`, `/events/[id]`, `/events/[id]/predictions`, `/events/[id]/feedback`, `/history`.
- **Session & Auth:** Uses `POST /api/auth/login` (returning `organizationName` in `data.user`) with Bearer JWT stored in `sessionStorage` (`foodwise_session`).
- **Local Commands (from `frontend/`):** `npm run dev` (development), `npm run typecheck` (TypeScript), `npm run lint` (ESLint), `npm run build` (Next.js production build), `npm run cf:build` (Cloudflare Workers OpenNext build).
- **Deployment Target:** Cloudflare Workers (`foodwise`) via `@opennextjs/cloudflare@1.20.20` and `.github/workflows/frontend-cicd.yml` (configuration validated locally; first production deployment pending).

> **Package Manager Note:** `frontend/package.json` declares `pnpm@12.3.4` and `frontend/pnpm-lock.yaml` is currently stale; frontend CI uses `npm ci` with `frontend/package-lock.json`.

For full integration details, see [docs/production/FRONTEND_HANDOFF.md](docs/production/FRONTEND_HANDOFF.md) and [docs/production/DEPLOYMENT.md](docs/production/DEPLOYMENT.md).

---

## Detailed Documentation

- **Architecture:** [System Architecture](docs/production/SYSTEM_ARCHITECTURE.md)
- **Database:** [Database Guide](docs/production/DATABASE.md) | [Entity Reference](docs/production/ENTITY.md) | [TiDB Compatibility Report](docs/FOODWISE_TIDB_COMPATIBILITY_TEST_REPORT.md)
- **API:** [REST API Contract](docs/production/API_CONTRACT.md)
- **Security & Operations:** [Security](docs/production/SECURITY.md) | [Operations](docs/production/OPERATIONS.md) | [Production Readiness Checklist](docs/production/PRODUCTION_READINESS_CHECKLIST.md)
- **Deployment:** [Deployment Guide](docs/production/DEPLOYMENT.md)
- **Testing & Reports:** [Implementation Report](docs/FOODWISE_BACKEND_IMPLEMENTATION_REPORT.md) | [API E2E Test Report](docs/FOODWISE_API_E2E_TEST_REPORT.md)
- **Developer Handoff:** [Frontend Handoff](docs/production/FRONTEND_HANDOFF.md) | [Production Docs Index](docs/production/README.md)

---

## Current Project Status

- **Implemented & Verified:** Core backend workflow (Auth incl. `organizationName` in login response, Dish, Event incl. paginated `GET /api/events`, Prediction via Gemini/Spring AI, Feedback, History), TiDB compatibility & `ddl-auto=validate`, CORS, Actuator health, in-memory rate limiting, multi-stage Docker image with local runtime verification, GitHub Actions backend CI/CD workflow, and the Next.js `16.4.6` frontend integrated end-to-end with the backend. Cloudflare Workers (`foodwise`) OpenNext build and `wrangler deploy --dry-run` are validated locally.
- **Pending Manual Activation:** Adding `RENDER_DEPLOY_HOOK_URL` in GitHub Secrets and triggering the first Render deployment from `main`, plus completing the first Cloudflare Workers production deployment and aligning backend `CORS_ALLOWED_ORIGINS` with the deployed `workers.dev` origin.
- **Known Limitations:** In-memory rate limiting is single-instance only; no refresh/logout endpoints; no OpenAPI/Swagger UI; no automated DB backup/restore verification in this repo; `frontend/package.json` declares `pnpm@12.3.4` while CI uses `npm ci` with `frontend/package-lock.json`.
