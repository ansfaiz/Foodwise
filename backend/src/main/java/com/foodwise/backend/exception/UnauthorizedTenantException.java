package com.foodwise.backend.exception;

/**
 * Thrown when the authenticated user or tenant cannot be resolved.
 */
public class UnauthorizedTenantException extends RuntimeException {
    public UnauthorizedTenantException(String message) {
        super(message);
    }
}
