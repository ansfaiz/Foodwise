package com.foodwise.backend.config;

import com.foodwise.backend.dto.response.ApiResponse;
import com.foodwise.backend.exception.CoreErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight, thread-safe in-memory per-instance fixed-window rate limiter.
 * Runs after JwtAuthenticationFilter so protected endpoints key by authenticated userId.
 *
 * <p>Note: Limits are held in memory per JVM instance and reset on restart.</p>
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MILLIS = 60_000L;
    private static final int CLEANUP_THRESHOLD = 256;

    private final boolean enabled;
    private final int loginPerMinute;
    private final int registerPerMinute;
    private final int predictionPerMinute;
    private final int defaultPerMinute;
    private final int maxBuckets;
    private final ObjectMapper objectMapper;

    private final ConcurrentHashMap<String, WindowCounter> buckets = new ConcurrentHashMap<>();
    private final AtomicInteger requestCounter = new AtomicInteger();

    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.login-per-minute:5}") int loginPerMinute,
            @Value("${app.rate-limit.register-per-minute:5}") int registerPerMinute,
            @Value("${app.rate-limit.prediction-per-minute:5}") int predictionPerMinute,
            @Value("${app.rate-limit.default-per-minute:100}") int defaultPerMinute,
            @Value("${app.rate-limit.max-buckets:10000}") int maxBuckets,
            ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.loginPerMinute = loginPerMinute;
        this.registerPerMinute = registerPerMinute;
        this.predictionPerMinute = predictionPerMinute;
        this.defaultPerMinute = defaultPerMinute;
        this.maxBuckets = maxBuckets;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String method = request.getMethod();
        if (HttpMethod.OPTIONS.matches(method)) {
            return true;
        }
        String path = request.getRequestURI();
        return path == null || path.startsWith("/actuator/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String path = request.getRequestURI();
        String method = request.getMethod();
        RateLimitRule rule = resolveRule(path, method, request);

        long now = System.currentTimeMillis();
        if (requestCounter.incrementAndGet() % CLEANUP_THRESHOLD == 0 || buckets.size() > maxBuckets) {
            evictExpired(now);
        }

        if (buckets.size() >= maxBuckets && !buckets.containsKey(rule.key())) {
            writeRateLimitedResponse(request, response, 60L);
            return;
        }

        WindowCounter counter = buckets.compute(rule.key(), (k, existing) -> {
            if (existing == null || now - existing.windowStartMs >= WINDOW_MILLIS) {
                return new WindowCounter(now, 1);
            }
            return new WindowCounter(existing.windowStartMs, existing.count + 1);
        });

        if (counter.count > rule.limit()) {
            long elapsedMs = Math.max(0L, now - counter.windowStartMs);
            long retryAfterSeconds = Math.max(1L, (WINDOW_MILLIS - elapsedMs + 999L) / 1000L);
            writeRateLimitedResponse(request, response, retryAfterSeconds);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private RateLimitRule resolveRule(String path, String method, HttpServletRequest request) {
        if ("/api/auth/login".equals(path) && HttpMethod.POST.matches(method)) {
            return new RateLimitRule("auth:login:" + resolveClientIp(request), loginPerMinute);
        }
        if ("/api/auth/register".equals(path) && HttpMethod.POST.matches(method)) {
            return new RateLimitRule("auth:register:" + resolveClientIp(request), registerPerMinute);
        }

        String actorKey = resolveActorKey(request);
        if (path != null && path.matches("^/api/events/[^/]+/predictions$") && HttpMethod.POST.matches(method)) {
            return new RateLimitRule("prediction:" + actorKey, predictionPerMinute);
        }
        return new RateLimitRule("default:" + actorKey, defaultPerMinute);
    }

    private String resolveActorKey(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated() && authentication.getPrincipal() != null) {
            return "user:" + authentication.getPrincipal();
        }
        return "ip:" + resolveClientIp(request);
    }

    /**
     * Uses the direct remote address to prevent arbitrary X-Forwarded-For spoofing.
     * In reverse-proxy deployments (e.g. Render), enable server.forward-headers-strategy
     * only when the proxy strips/overwrites client-supplied forwarded headers.
     */
    private String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr;
    }

    private void evictExpired(long now) {
        Iterator<Map.Entry<String, WindowCounter>> it = buckets.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, WindowCounter> entry = it.next();
            if (now - entry.getValue().windowStartMs >= WINDOW_MILLIS) {
                it.remove();
            }
        }
    }

    private void writeRateLimitedResponse(
            HttpServletRequest request,
            HttpServletResponse response,
            long retryAfterSeconds) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        String path = request.getRequestURI();
        if (path != null && path.startsWith("/api/auth/")) {
            objectMapper.writeValue(
                    response.getWriter(),
                    ApiResponse.error("Too many requests. Please retry after " + retryAfterSeconds + " seconds."));
        } else {
            objectMapper.writeValue(
                    response.getWriter(),
                    CoreErrorResponse.of(
                            Instant.now(),
                            HttpStatus.TOO_MANY_REQUESTS.value(),
                            "RATE_LIMIT_EXCEEDED",
                            "Too many requests. Please retry after " + retryAfterSeconds + " seconds."));
        }
    }

    void clearBuckets() {
        buckets.clear();
    }

    private record RateLimitRule(String key, int limit) {
    }

    private record WindowCounter(long windowStartMs, int count) {
    }
}
