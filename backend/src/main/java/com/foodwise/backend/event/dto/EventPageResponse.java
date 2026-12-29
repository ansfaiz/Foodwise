package com.foodwise.backend.event.dto;

import java.util.List;

public record EventPageResponse(
        int page,
        int size,
        long totalElements,
        int totalPages,
        List<EventSummaryResponse> content
) {
}
