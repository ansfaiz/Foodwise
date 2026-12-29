package com.foodwise.backend.event.dto;

public record RemoveEventDishResponse(
        Long eventId,
        Long eventDishId,
        String outcome
) {
}
