package com.foodwise.backend.dto.request;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.foodwise.backend.validation.NormalizedEmail;
import com.foodwise.backend.validation.Utf8ByteLength;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Locale;

/**
 * Request payload for POST /api/auth/login.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginRequest {

    @NotBlank(message = "Email is required")
    @NormalizedEmail(message = "Must be a valid email address")
    private String email;

    @NotNull(message = "Password is required")
    @Utf8ByteLength(min = 1, max = 72, message = "Password must be between 1 and 72 UTF-8 bytes")
    private String password;

    @JsonSetter("email")
    public void setEmail(String email) {
        this.email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
