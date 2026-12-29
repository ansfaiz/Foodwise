package com.foodwise.backend.event.dto;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.event.DishServingStatus;

import java.util.List;

public record AddEventDishesResponse(
        Long eventId,
        List<AddedItem> added
) {
    public record AddedItem(
            Long eventDishId,
            Long dishId,
            CanonicalUnit unit,
            DishServingStatus servingStatus,
            boolean unplanned,
            boolean addedAfterPrediction
    ) {
    }
}
