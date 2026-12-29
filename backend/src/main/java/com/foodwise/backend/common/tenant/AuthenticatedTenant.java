package com.foodwise.backend.common.tenant;

/**
 * Authenticated actor and tenant resolved from JWT userId and UserRepository.
 */
public record AuthenticatedTenant(Long userId, Long organizationId) {
}
