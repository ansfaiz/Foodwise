# FoodWise Backend — Deployment Guide

## 1. Runtime & Build Requirements

- **Java:** `21` (`pom.xml` `<java.version>21</java.version>`)
- **Spring Boot:** `4.2.1`
- **Spring AI:** `2.1.0`
- **Maven Wrapper:** `backend/mvnw` / `backend/mvnw.cmd`
- **Default Port:** `8080` (`server.address=0.0.0.0`, `server.port=${PORT:8080}`)
- **Docker:** Multi-stage build at `backend/Dockerfile` with `backend/.dockerignore` (non-root `foodwise` user, Java 21 JRE Alpine runtime)

### Render Manual Docker Web Service Settings

- **Runtime:** Docker
- **Root Directory / Build Context:** `backend`
- **Dockerfile Path:** `backend/Dockerfile` (or `Dockerfile` when Root Directory is `backend`)
- **Health Check Path:** `/actuator/health`
- **Expected Port:** Bound dynamically to Render's `PORT` env var on `0.0.0.0`

### Local Docker Commands

```bash
docker build -t foodwise-backend:local backend/
docker run --rm -p 8080:8080 \
  -e JWT_SECRET="<32+-byte-secret>" \
  -e SPRING_DATASOURCE_URL="jdbc:postgresql://<host>:5432/<db>?sslmode=require" \
  -e SPRING_DATASOURCE_USERNAME="<user>" \
  -e SPRING_DATASOURCE_PASSWORD="<password>" \
  -e GEMINI_API_KEY="<key>" \
  -e CORS_ALLOWED_ORIGINS="https://your-frontend.example.com" \
  foodwise-backend:local
```

---

## 2. Build & Run Commands

```bash
# From backend/
./mvnw test
./mvnw clean package -DskipTests
java -jar target/backend-0.0.1-SNAPSHOT.jar
```

Or run in development:

```bash
./mvnw spring-boot:run
```

---

## 3. Environment Variables

From `backend/src/main/resources/application.properties`:

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `JWT_SECRET` | **Yes** | *(none — fails startup if missing or < 32 bytes)* | HS256 signing secret (Base64 or raw UTF-8) |
| `SPRING_DATASOURCE_URL` | **Yes** (in prod) | `jdbc:postgresql://localhost:5432/foodwise` | TiDB Cloud Starter JDBC URL (`sslmode=require`) |
| `SPRING_DATASOURCE_USERNAME` | **Yes** (in prod) | `foodwise` | Database username |
| `SPRING_DATASOURCE_PASSWORD` | **Yes** (in prod) | *(empty)* | Database password |
| `GEMINI_API_KEY` | **Yes** (for predictions) | *(empty)* | Google Gemini API key for Spring AI |
| `GEMINI_MODEL` | Optional | `gemini-3.5-flash-lite` | Gemini model name |
| `GEMINI_TIMEOUT_MS` | Optional | `15000` | AI request timeout (ms) |
| `JWT_EXPIRATION_SECONDS` | Optional | `3600` | JWT TTL in seconds |
| `APP_TIMEZONE` | Optional | `Asia/Kolkata` | Application timezone (`ClockConfig`) |
| `APP_HISTORY_TOP_K` | Optional | `7` | Max historical records passed to Gemini |
| `SPRING_JPA_DDL_AUTO` | Optional | `validate` | Hibernate schema mode (`validate` recommended) |
| `PORT` | Optional (set by Render) | `8080` | HTTP listen port |
| `CORS_ALLOWED_ORIGINS` | Optional | `http://localhost:5173` | Comma-separated allowed frontend origins |
| `RATE_LIMIT_ENABLED` | Optional | `true` | Enable in-memory rate limiting |
| `RATE_LIMIT_LOGIN_PER_MINUTE` | Optional | `5` | Login limit per IP/minute |
| `RATE_LIMIT_REGISTER_PER_MINUTE` | Optional | `5` | Register limit per IP/minute |
| `RATE_LIMIT_PREDICTION_PER_MINUTE` | Optional | `5` | Prediction limit per user/minute |
| `RATE_LIMIT_DEFAULT_PER_MINUTE` | Optional | `100` | Default business API limit per user/minute |
| `RATE_LIMIT_MAX_BUCKETS` | Optional | `10000` | Max bounded in-memory rate-limit entries |

Never commit real secrets or API keys to source control.

---

## 4. Health Checks & Profiles

- **Spring Profiles:** No custom `application-*.properties` profiles are configured.
- **Health Check Endpoint:** Spring Boot Actuator is **not** currently configured in `pom.xml`. Use a TCP check on port `8080` or verify startup logs until Actuator is added.
- **Fixed AI Options:** `temperature=0.2`, `response-mime-type=application/json`.


---

## 5. GitHub Actions CI/CD (Render Deploy Hook)

Workflow: [.github/workflows/backend-cicd.yml](../../.github/workflows/backend-cicd.yml)

- **Production branch:** `main`
- **Triggers:** `push` and `pull_request` to `main` when `backend/**` or `.github/workflows/backend-cicd.yml` changes.
- **Permissions:** `contents: read` (minimal).
- **CI job (`ci`):** Checks out repo, sets up Temurin Java 21 with Maven cache (`backend/pom.xml`), runs `./mvnw -B test` in `backend/`, and builds `foodwise-backend:ci` with `docker build -t foodwise-backend:ci -f backend/Dockerfile backend`. No production secrets are used and no image is pushed.
- **CD job (`deploy`):** Depends on `ci`, runs **only** on `push` to `main` (never on PRs), and sends an HTTP `POST` to `${{ secrets.RENDER_DEPLOY_HOOK_URL }}` without printing the URL.

### Required Manual Setup

1. Add repository secret **`RENDER_DEPLOY_HOOK_URL`** in GitHub → *Settings* → *Secrets and variables* → *Actions*.
2. In Render, keep **Auto-Deploy** disabled so GitHub Actions is the only deployment trigger.
3. Keep all runtime secrets (`JWT_SECRET`, TiDB datasource credentials, `GEMINI_API_KEY`, `CORS_ALLOWED_ORIGINS`) configured only in Render.

### Monitoring & Troubleshooting

- Monitor CI/CD runs under GitHub → *Actions* → *Backend CI/CD*.
- Monitor container build, startup, and `/actuator/health` probes in the Render dashboard logs.
- If `deploy` fails with `Missing required GitHub repository secret RENDER_DEPLOY_HOOK_URL`, verify the secret name matches exactly.
