package com.foodwise.backend.prediction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface PredictionRepository extends JpaRepository<Prediction, Long> {

    Optional<Prediction> findByIdAndEventIdAndOrganizationId(Long id, Long eventId, Long organizationId);

    Optional<Prediction> findTopByEventIdAndOrganizationIdAndLatestTrue(Long eventId, Long organizationId);

    boolean existsByEventIdAndOrganizationId(Long eventId, Long organizationId);

    boolean existsByEventIdAndOrganizationIdAndStatus(Long eventId, Long organizationId, PredictionStatus status);

    @Query("select coalesce(max(p.version), 0) from Prediction p where p.eventId = :eventId and p.organizationId = :orgId")
    int findMaxVersionByEventId(@Param("eventId") Long eventId, @Param("orgId") Long orgId);

    @Modifying(flushAutomatically = true)
    @Query("""
        update Prediction p set p.latest = false, p.updatedAt = :now
        where p.organizationId = :orgId and p.eventId = :eventId and p.latest = true
        """)
    int retireLatest(@Param("orgId") Long orgId, @Param("eventId") Long eventId, @Param("now") Instant now);
}
