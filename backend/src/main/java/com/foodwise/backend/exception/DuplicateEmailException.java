package com.foodwise.backend.exception;

/**
 * Thrown when attempting to register with an email address that is already registered.
 */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String message) {
        super(message);
    }
}
