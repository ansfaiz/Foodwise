package com.foodwise.backend.common.tenant;

import com.foodwise.backend.exception.UnauthorizedTenantException;
import com.foodwise.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves the authenticated userId and organizationId from SecurityContextHolder and UserRepository.
 * Never trusts organizationId supplied by client requests.
 */
@Service
@RequiredArgsConstructor
public class TenantContextService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public AuthenticatedTenant requireCurrentTenant() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new UnauthorizedTenantException("Authentication required");
        }
        Long organizationId = userRepository.findOrganizationIdById(userId)
                .orElseThrow(() -> new UnauthorizedTenantException("Authenticated user not found"));
        return new AuthenticatedTenant(userId, organizationId);
    }
}
