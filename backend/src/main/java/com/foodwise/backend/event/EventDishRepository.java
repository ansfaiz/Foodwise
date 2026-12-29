package com.foodwise.backend.event;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventDishRepository extends JpaRepository<EventDish, Long> {

    List<EventDish> findByEventIdAndOrganizationIdOrderByIdAsc(Long eventId, Long organizationId);

    Optional<EventDish> findByIdAndEventIdAndOrganizationId(Long id, Long eventId, Long organizationId);

    Optional<EventDish> findByEventIdAndDishIdAndOrganizationId(Long eventId, Long dishId, Long organizationId);

    boolean existsByDishIdAndOrganizationId(Long dishId, Long organizationId);

    @Query("""
        select case when (
            exists (select 1 from PredictionItem pi where pi.eventDishId = :eventDishId and pi.organizationId = :orgId)
            or exists (select 1 from HistoricalConsumptionRecord h where h.eventDishId = :eventDishId and h.organizationId = :orgId)
        ) then true else false end
        """)
    boolean isReferencedByPredictionOrHistory(@Param("eventDishId") Long eventDishId, @Param("orgId") Long orgId);
}
