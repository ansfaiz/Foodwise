package com.foodwise.backend.history;

import com.foodwise.backend.event.DishServingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface HistoricalConsumptionRecordRepository extends JpaRepository<HistoricalConsumptionRecord, Long> {

    Optional<HistoricalConsumptionRecord> findByEventIdAndDishIdAndOrganizationId(
            Long eventId, Long dishId, Long organizationId);

    List<HistoricalConsumptionRecord> findByEventIdAndOrganizationId(Long eventId, Long organizationId);

    @Query("""
        select h from HistoricalConsumptionRecord h
        where h.organizationId = :orgId
          and h.dishId = :dishId
          and h.eventDate < :targetEventDate
          and h.eventId <> :targetEventId
          and h.servingStatus = :servedStatus
          and h.actualConsumedQuantity is not null
        order by h.eventDate desc, h.id desc
        """)
    List<HistoricalConsumptionRecord> findDishHistoryForPrediction(
            @Param("orgId") Long orgId,
            @Param("dishId") Long dishId,
            @Param("targetEventDate") LocalDate targetEventDate,
            @Param("targetEventId") Long targetEventId,
            @Param("servedStatus") DishServingStatus servedStatus,
            Pageable pageable);

    @Query("""
        select h from HistoricalConsumptionRecord h
        where h.organizationId = :orgId
          and (:mlEligibleOnly = false or h.mlEligible = true)
          and (:requirePredictionLineage = false or h.predictionId is not null)
          and (:dishId is null or h.dishId = :dishId)
          and (:fromDate is null or h.eventDate >= :fromDate)
          and (:toDate is null or h.eventDate <= :toDate)
        order by h.eventDate desc, h.id desc
        """)
    Page<HistoricalConsumptionRecord> searchRecords(
            @Param("orgId") Long orgId,
            @Param("mlEligibleOnly") boolean mlEligibleOnly,
            @Param("requirePredictionLineage") boolean requirePredictionLineage,
            @Param("dishId") Long dishId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable);
}
