package com.foodwise.backend.ai;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.prediction.ConfidenceLevel;

import java.math.BigDecimal;
import java.util.List;

/**
 * Structured prediction payload returned by Gemini and validated before persistence.
 */
public record GeminiPredictionPayload(
        ConfidenceLevel overallConfidence,
        List<Item> items
) {
    public record Item(
            Long eventDishId,
            Long dishId,
            BigDecimal estimatedConsumption,
            CanonicalUnit unit,
            ConfidenceLevel confidence,
            String reasoning,
            List<String> assumptions
    ) {
    }
}
