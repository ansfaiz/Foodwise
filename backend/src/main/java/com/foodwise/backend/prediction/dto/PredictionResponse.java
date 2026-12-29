package com.foodwise.backend.prediction.dto;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.prediction.ConfidenceLevel;
import com.foodwise.backend.prediction.PredictionBasis;
import com.foodwise.backend.prediction.PredictionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PredictionResponse(
        Long id,
        Long eventId,
        Integer version,
        boolean isLatest,
        PredictionStatus status,
        boolean stale,
        PredictionBasis predictionBasis,
        Integer historicalRecordsUsed,
        Integer expectedGuestCount,
        ConfidenceLevel overallConfidence,
        String modelName,
        String promptVersion,
        Instant generatedAt,
        List<ItemDto> items
) {
    public record ItemDto(
            Long predictionItemId,
            Long eventDishId,
            Long dishId,
            BigDecimal estimatedConsumption,
            CanonicalUnit unit,
            ConfidenceLevel confidence,
            String reasoning,
            List<String> assumptions
    ) {
    }
}
