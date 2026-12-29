package com.foodwise.backend.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

/**
 * Standard error response envelope for FoodWise core module endpoints (v1.3.2 Section 13.6).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CoreErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        Map<String, Object> details
) {
    public static CoreErrorResponse of(Instant timestamp, int status, String code, String message) {
        return new CoreErrorResponse(timestamp, status, code, message, null);
    }

    public static CoreErrorResponse of(Instant timestamp, int status, String code, String message, Map<String, Object> details) {
        return new CoreErrorResponse(timestamp, status, code, message, details);
    }
}
