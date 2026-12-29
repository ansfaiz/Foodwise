package com.foodwise.backend.prediction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PredictionItemRepository extends JpaRepository<PredictionItem, Long> {

    List<PredictionItem> findByPredictionIdAndOrganizationIdOrderByIdAsc(Long predictionId, Long organizationId);

    Optional<PredictionItem> findByPredictionIdAndEventDishIdAndOrganizationId(
            Long predictionId, Long eventDishId, Long organizationId);
}
