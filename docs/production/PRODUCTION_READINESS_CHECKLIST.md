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

---

## Frontend / Cloudflare Workers Deployment Readiness

| Area | Status | Notes / Evidence |
|---|---|---|
| OpenNext & Wrangler config | `VERIFIED` | `frontend/open-next.config.ts` & `frontend/wrangler.jsonc` (Worker name `foodwise`) validated via `npm run cf:build` & `wrangler deploy --dry-run` (`1086.91 KiB` gzip) |
| PR CI workflow | `IMPLEMENTED` | `.github/workflows/frontend-cicd.yml` runs `next typegen`, `typecheck`, `lint`, `cf:build`, and artifact checks on PRs to `main` (no deploy) |
| GitHub Actions secrets | `IMPLEMENTED` | References `CLOUDFLARE_API_TOKEN`, `CLOUDFLARE_ACCOUNT_ID`, `NEXT_PUBLIC_API_BASE_URL` (values not verified from repo) |
| Production API URL enforcement | `IMPLEMENTED` | Deploy job requires `https://` and rejects `localhost`/`127.0.0.1` |
| Package manager consistency | `PARTIALLY IMPLEMENTED` | `frontend/package.json` declares `pnpm@12.3.4` (`pnpm-lock.yaml` stale); CI uses `npm ci` with `frontend/package-lock.json` |
| Backend CORS origin alignment | `NOT VERIFIED` | Confirm `CORS_ALLOWED_ORIGINS` includes `https://foodwise.<account-subdomain>.workers.dev` |
| First production deployment | `NOT VERIFIED` | Pending first merge to `main` on Cloudflare Workers |
| Live prod frontend-backend test | `NOT VERIFIED` | Local browser E2E passed; live Cloudflare deployment verification pending |
| Custom domain & TLS | `NOT IMPLEMENTED` | Using `workers.dev` for initial deployment; custom domain not yet configured |
