package com.foodwise.backend.event.dto;

import com.foodwise.backend.event.Event;
import com.foodwise.backend.event.EventStatus;

import java.time.LocalDate;

public record EventSummaryResponse(
        Long id,
        String name,
        LocalDate eventDate,
        Integer expectedGuestCount,
        EventStatus status
) {
    public static EventSummaryResponse from(Event event) {
        return new EventSummaryResponse(
                event.getId(),
                event.getName(),
                event.getEventDate(),
                event.getExpectedGuestCount(),
                event.getStatus()
        );
    }
}
