package com.foodwise.backend.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * Validator for {@link NormalizedEmail}. Trims the input before checking length and format.
 */
public class NormalizedEmailValidator implements ConstraintValidator<NormalizedEmail, String> {

    private static final int MAX_EMAIL_LENGTH = 254;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$"
    );

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return true; // Handled by @NotBlank
        }
        return trimmed.length() <= MAX_EMAIL_LENGTH && EMAIL_PATTERN.matcher(trimmed).matches();
    }
}
