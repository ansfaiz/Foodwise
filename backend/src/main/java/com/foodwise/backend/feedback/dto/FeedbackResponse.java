package com.foodwise.backend.feedback.dto;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.EventStatus;
import com.foodwise.backend.event.dto.OtherCategoryCountsDto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record FeedbackResponse(
        Long eventId,
        EventStatus status,
        Integer feedbackRevision,
        Long feedbackPredictionId,
        Integer actualGuestCount,
        OtherCategoryCountsDto actualOtherCategoryCounts,
        Instant feedbackSubmittedAt,
        String feedbackNotes,
        List<DishOutcomeDto> dishOutcomes,
        List<Map<String, Object>> revisionHistory
) {
    public record DishOutcomeDto(
            Long eventDishId,
            Long dishId,
            DishServingStatus servingStatus,
            CanonicalUnit unit,
            boolean addedAfterPrediction,
            BigDecimal preparedQuantity,
            BigDecimal actualConsumedQuantity,
            BigDecimal leftoverQuantity,
            String outcomeNotes
    ) {
    }
}
