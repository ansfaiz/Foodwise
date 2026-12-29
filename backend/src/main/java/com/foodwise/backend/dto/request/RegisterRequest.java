package com.foodwise.backend.dto.request;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.foodwise.backend.entity.OrganizationType;
import com.foodwise.backend.validation.IsoCountryCode;
import com.foodwise.backend.validation.NormalizedEmail;
import com.foodwise.backend.validation.TrimmedSize;
import com.foodwise.backend.validation.Utf8ByteLength;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Locale;

/**
 * Request payload for POST /api/auth/register.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterRequest {

    @NotBlank(message = "Full name is required")
    @TrimmedSize(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    private String fullName;

    @NotBlank(message = "Email is required")
    @NormalizedEmail(message = "Must be a valid email address")
    private String email;

    @NotNull(message = "Password is required")
    @Utf8ByteLength(min = 8, max = 72, message = "Password must be between 8 and 72 UTF-8 bytes")
    private String password;

    @NotNull(message = "Organization details are required")
    @Valid
    private OrganizationRequest organization;

    @JsonSetter("email")
    public void setEmail(String email) {
        this.email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OrganizationRequest {

        @NotBlank(message = "Organization name is required")
        @TrimmedSize(min = 2, max = 150, message = "Organization name must be between 2 and 150 characters")
        private String organizationName;

        @NotNull(message = "Organization type is required")
        private OrganizationType organizationType;

        @NotBlank(message = "Address line is required")
        @TrimmedSize(min = 3, max = 200, message = "Address line must be between 3 and 200 characters")
        private String addressLine;

        @NotBlank(message = "City is required")
        @TrimmedSize(min = 2, max = 100, message = "City must be between 2 and 100 characters")
        private String city;

        @TrimmedSize(max = 100, message = "State must not exceed 100 characters")
        private String state;

        @TrimmedSize(max = 20, message = "Postal code must not exceed 20 characters")
        private String postalCode;

        @NotBlank(message = "Country is required")
        @IsoCountryCode(message = "Must be a valid ISO 3166-1 alpha-2 country code")
        private String country;

        @JsonSetter("country")
        public void setCountry(String country) {
            this.country = country == null ? null : country.trim().toUpperCase(Locale.ROOT);
        }

        @JsonSetter("state")
        public void setState(String state) {
            this.state = normalizeOptional(state);
        }

        @JsonSetter("postalCode")
        public void setPostalCode(String postalCode) {
            this.postalCode = normalizeOptional(postalCode);
        }

        private static String normalizeOptional(String value) {
            if (value == null) {
                return null;
            }
            String trimmed = value.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
    }
}
