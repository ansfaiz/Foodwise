package com.foodwise.backend.history.dto;

import java.util.List;

public record HistoricalRecordPageResponse(
        int page,
        int size,
        long totalElements,
        List<HistoricalRecordDto> content
) {
}
