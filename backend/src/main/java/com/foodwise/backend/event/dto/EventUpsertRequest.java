package com.foodwise.backend.event.dto;

import com.foodwise.backend.event.EventType;
import com.foodwise.backend.event.MealType;
import com.foodwise.backend.event.ServingStyle;
import com.foodwise.backend.validation.TrimmedSize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record EventUpsertRequest(
        @NotBlank(message = "Event name is required")
        @TrimmedSize(min = 1, max = 160, message = "Event name must be between 1 and 160 characters")
        String name,

        @NotNull(message = "eventDate is required")
        LocalDate eventDate,

        @NotNull(message = "eventType is required")
        EventType eventType,

        @NotNull(message = "mealType is required")
        MealType mealType,

        @NotNull(message = "servingStyle is required")
        ServingStyle servingStyle,

        @NotNull(message = "isFestivalOrHoliday is required")
        Boolean isFestivalOrHoliday,

        @NotNull(message = "expectedGuestCount is required")
        @Min(value = 1, message = "expectedGuestCount must be positive")
        Integer expectedGuestCount,

        @Size(max = 1000, message = "notes must be at most 1000 characters")
        String notes,

        @NotNull(message = "plannedOtherCategoryCounts is required")
        @Valid
        OtherCategoryCountsDto plannedOtherCategoryCounts,

        Object mainCourseDishes,
        Object dishes
) {
}
