package com.foodwise.backend.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

/**
 * Validator for {@link Utf8ByteLength}. Does not trim or modify the input value.
 */
public class Utf8ByteLengthValidator implements ConstraintValidator<Utf8ByteLength, String> {

    private int min;
    private int max;

    @Override
    public void initialize(Utf8ByteLength annotation) {
        this.min = annotation.min();
        this.max = annotation.max();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        int byteLength = value.getBytes(StandardCharsets.UTF_8).length;
        return byteLength >= min && byteLength <= max;
    }
}
