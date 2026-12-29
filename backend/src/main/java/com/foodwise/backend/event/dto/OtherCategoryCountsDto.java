package com.foodwise.backend.event.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OtherCategoryCountsDto(
        @NotNull(message = "starterCount is required") @Min(0) Integer starterCount,
        @NotNull(message = "dessertCount is required") @Min(0) Integer dessertCount,
        @NotNull(message = "beverageCount is required") @Min(0) Integer beverageCount,
        @NotNull(message = "saladCount is required") @Min(0) Integer saladCount,
        @NotNull(message = "accompanimentCount is required") @Min(0) Integer accompanimentCount,
        @NotNull(message = "otherCount is required") @Min(0) Integer otherCount
) {
}
