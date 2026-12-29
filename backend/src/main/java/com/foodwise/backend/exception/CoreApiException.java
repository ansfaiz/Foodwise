package com.foodwise.backend.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.Map;

/**
 * Base exception for FoodWise core module API errors mapped to v1.3.2 Section 13.6 error codes.
 */
@Getter
public class CoreApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Map<String, Object> details;

    public CoreApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null);
    }

    public CoreApiException(HttpStatus status, String code, String message, Map<String, Object> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details;
    }
}
