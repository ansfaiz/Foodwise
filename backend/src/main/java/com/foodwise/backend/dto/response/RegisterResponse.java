package com.foodwise.backend.dto.response;

import com.foodwise.backend.entity.OrganizationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Response payload for POST /api/auth/register.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterResponse {

    private Long id;
    private String fullName;
    private String email;
    private OrganizationSummary organization;
    private Instant createdAt;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OrganizationSummary {
        private Long id;
        private String organizationName;
        private OrganizationType organizationType;
        private String addressLine;
        private String city;
        private String state;
        private String postalCode;
        private String country;
    }
}
