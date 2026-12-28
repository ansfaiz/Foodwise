package com.foodwise.backend.exception;

/**
 * Thrown when login authentication fails due to invalid email or password.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
