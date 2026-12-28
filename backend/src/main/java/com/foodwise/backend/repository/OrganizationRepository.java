package com.foodwise.backend.repository;

import com.foodwise.backend.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for Organization persistence operations.
 */
@Repository
public interface OrganizationRepository extends JpaRepository<Organization, Long> {
}
