package com.foodwise.backend.event.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record AddEventDishesRequest(
        @NotEmpty(message = "dishes must not be empty")
        @Valid
        List<Item> dishes
) {
    public record Item(
            @NotNull(message = "dishId is required")
            Long dishId,

            @DecimalMin(value = "0.000", message = "plannedPortionQty must be non-negative")
            BigDecimal plannedPortionQty,

            @Size(max = 500, message = "notes must be at most 500 characters")
            String notes,

            Boolean unplanned,

            Object unit
    ) {
    }
}
