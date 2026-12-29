package com.foodwise.backend.event.dto;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.EventStatus;
import com.foodwise.backend.event.EventType;
import com.foodwise.backend.event.MealType;
import com.foodwise.backend.event.ServingStyle;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record EventDetailResponse(
        Long id,
        String name,
        LocalDate eventDate,
        EventType eventType,
        MealType mealType,
        ServingStyle servingStyle,
        boolean isFestivalOrHoliday,
        Integer expectedGuestCount,
        Integer actualGuestCount,
        EventStatus status,
        String notes,
        List<EventDishSummaryDto> mainCourseDishes,
        OtherCategoryCountsDto plannedOtherCategoryCounts,
        OtherCategoryCountsDto actualOtherCategoryCounts,
        Integer feedbackRevision,
        Long feedbackPredictionId
) {
    public record EventDishSummaryDto(
            Long eventDishId,
            Long dishId,
            String name,
            CanonicalUnit unit,
            BigDecimal plannedPortionQty,
            DishServingStatus servingStatus,
            boolean unplanned,
            boolean addedAfterPrediction,
            String notes
    ) {
    }
}
