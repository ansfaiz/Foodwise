# FoodWise Backend — Production Readiness Checklist

**Status Legend:** `IMPLEMENTED` | `VERIFIED` | `PARTIALLY IMPLEMENTED` | `NOT IMPLEMENTED` | `NOT VERIFIED` | `RECOMMENDED`

> Passing E2E tests verifies core functional behavior, **not** full production readiness.

| Area | Status | Notes / Evidence |
|---|---|---|
| Environment variable configuration | `IMPLEMENTED` | `application.properties` uses env vars for DB, JWT, Gemini |
| Secrets management | `PARTIALLY IMPLEMENTED` | Env-var based; no vault/secret manager integration |
| JWT secret strength | `IMPLEMENTED` | `JwtService` enforces `>= 32` bytes (256-bit) at startup |
| JWT secret rotation & revocation | `NOT IMPLEMENTED` | Single static HS256 secret; no refresh token or blacklist |
| CORS configuration | `VERIFIED` | Explicit `CORS_ALLOWED_ORIGINS` in `SecurityConfig`; tested allowed/disallowed preflight |
| Rate limiting | `VERIFIED` | In-memory per-instance `RateLimitFilter` (`429` + `Retry-After`); not distributed across replicas |
| Request validation | `VERIFIED` | Jakarta Validation + custom validators tested in E2E |
| Database schema validation | `VERIFIED` | `ddl-auto=validate` verified against TiDB Cloud Starter |
| Database backups & recovery | `NOT VERIFIED` | Must be configured in TiDB Cloud Starter |
| Health checks & monitoring | `VERIFIED` | `spring-boot-starter-actuator` exposing `/actuator/health` & `/actuator/info` (`show-details=never`) |
| Structured logging & alerting | `PARTIALLY IMPLEMENTED` | Standard SLF4J logging only; no JSON shipping/alerts |
| Error handling | `VERIFIED` | `GlobalExceptionHandler` handles auth, core, lock, and TiDB errors |
| Gemini timeout & retry | `PARTIALLY IMPLEMENTED` | `app.ai.timeout-ms=15000` configured; no automatic HTTP retry |
| Connection pooling | `IMPLEMENTED` | Default Spring Boot HikariCP (not explicitly tuned) |
| HTTPS / reverse proxy | `NOT IMPLEMENTED` | App serves HTTP on `8080`; TLS must terminate at proxy |
| Dependency vulnerability scan | `NOT VERIFIED` | No automated scan configured in Maven/CI |
| Resource limits / deployment manifests | `VERIFIED` | `backend/Dockerfile` built & runtime-verified locally against TiDB Cloud Starter; `.github/workflows/backend-cicd.yml` added (secret & deploy pending) |
