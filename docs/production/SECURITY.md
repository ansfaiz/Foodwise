# FoodWise Backend — Security Documentation

## 1. Verified Implemented Controls

| Control | Implementation | Source |
|---|---|---|
| Stateless JWT auth | `SessionCreationPolicy.STATELESS`, `JwtAuthenticationFilter` | `SecurityConfig.java`, `JwtAuthenticationFilter.java` |
| JWT signing & validation | HS256 (`jjwt 0.12.7`), `sub` + `iat` + `exp`, minimum 256-bit (32-byte) secret enforced at startup | `JwtService.java` |
| User existence check | `userRepository.existsById(userId)` on each authenticated request | `JwtAuthenticationFilter.java` |
| Password hashing | `BCryptPasswordEncoder` | `SecurityConfig.java` |
| Tenant isolation | `organizationId` derived from authenticated `userId` in DB; composite FKs enforce same-org integrity | `TenantContextService.java`, `v1.3.2_core_module.sql` |
| Cross-org access denial | Scoped queries return `404 Not Found` (`RESOURCE_NOT_FOUND`) for other orgs' IDs | Verified in E2E tests |
| Input validation | Jakarta Validation + custom validators (`NormalizedEmail`, `IsoCountryCode`, `TrimmedSize`, `Utf8ByteLength`) | `validation/` package |
| Error response safety | `GlobalExceptionHandler` returns structured envelopes without stack traces; passwords never returned | `GlobalExceptionHandler.java` |
| CSRF | Disabled (appropriate for stateless Bearer JWT API) | `SecurityConfig.java` |
| CORS | Explicit comma-separated origins (`app.cors.allowed-origins`), `GET/POST/PUT/PATCH/DELETE/OPTIONS`, headers `Authorization/Content-Type/Accept`, `allowCredentials=false` | `SecurityConfig.java` |
| Rate limiting | Thread-safe in-memory per-instance fixed-window limiter (`429` + `Retry-After`); auth keyed by remote IP, core APIs keyed by authenticated `userId`, `/actuator/**` excluded | `RateLimitFilter.java` |
| Public routes | `OPTIONS /**`, `POST /api/auth/register`, `POST /api/auth/login`, `GET /actuator/health`, `GET /actuator/info` | `SecurityConfig.java` |

---

## 2. Production Security Gaps (Not Implemented)

- **Distributed Rate Limiting:** Current `RateLimitFilter` is in-memory per JVM instance and resets on restart; not shared across multiple replicas.
- **Forwarded Client IP:** `RateLimitFilter` uses `request.getRemoteAddr()` to prevent arbitrary `X-Forwarded-For` spoofing; behind Render's proxy, enable `server.forward-headers-strategy` only when proxy overwrite guarantees are verified.
- **Refresh Tokens / Token Revocation:** JWTs cannot be revoked before expiry (`expiresIn: 3600`s by default).
- **JWT Secret Rotation:** Single static secret (`JWT_SECRET`); no dual-key rotation mechanism.
- **RBAC / Roles:** All authenticated users have empty authorities (`Collections.emptyList()`); no role-based permissions within an organization.
- **Security Headers / HTTPS:** Must be enforced at the reverse proxy / load balancer layer.
