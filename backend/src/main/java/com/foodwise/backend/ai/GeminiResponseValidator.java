package com.foodwise.backend.ai;

import com.foodwise.backend.event.EventDish;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GeminiResponseValidator {

    private final ObjectMapper objectMapper;

    public GeminiPredictionPayload parseAndValidate(String rawJson, List<EventDish> plannedDishes) {
        GeminiPredictionPayload parsed;
        try {
            parsed = objectMapper.readValue(rawJson, GeminiPredictionPayload.class);
        } catch (Exception ex) {
            throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_RESPONSE_INVALID,
                    "AI response could not be parsed as structured prediction JSON.");
        }

        if (parsed == null || parsed.overallConfidence() == null || parsed.items() == null) {
            throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_RESPONSE_INVALID,
                    "AI response is missing overallConfidence or items.");
        }
        if (parsed.items().size() != plannedDishes.size()) {
            throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_RESPONSE_INVALID,
                    "AI response item count does not match planned dishes.");
        }

        Map<Long, EventDish> byEventDishId = new HashMap<>();
        for (EventDish ed : plannedDishes) {
            byEventDishId.put(ed.getId(), ed);
        }

        Map<Long, GeminiPredictionPayload.Item> seen = new HashMap<>();
        for (GeminiPredictionPayload.Item item : parsed.items()) {
            if (item.eventDishId() == null || item.dishId() == null
                    || item.estimatedConsumption() == null || item.unit() == null || item.confidence() == null) {
                throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_RESPONSE_INVALID,
                        "AI response item contains missing required fields.");
            }
            if (item.estimatedConsumption().compareTo(BigDecimal.ZERO) < 0) {
                throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_RESPONSE_INVALID,
                        "AI response item contains negative estimatedConsumption.");
            }
            EventDish expected = byEventDishId.get(item.eventDishId());
            if (expected == null || !expected.getDishId().equals(item.dishId()) || expected.getUnit() != item.unit()) {
                throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_RESPONSE_INVALID,
                        "AI response item does not match planned event dish or unit.");
            }
            if (seen.put(item.eventDishId(), item) != null) {
                throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_RESPONSE_INVALID,
                        "AI response contains duplicate eventDishId.");
            }
        }

        List<GeminiPredictionPayload.Item> normalizedItems = parsed.items().stream()
                .map(i -> new GeminiPredictionPayload.Item(
                        i.eventDishId(),
                        i.dishId(),
                        i.estimatedConsumption().setScale(3, RoundingMode.HALF_UP),
                        i.unit(),
                        i.confidence(),
                        i.reasoning() != null && i.reasoning().length() > 1000
                                ? i.reasoning().substring(0, 1000) : i.reasoning(),
                        i.assumptions() != null ? i.assumptions() : List.of()
                ))
                .toList();

        return new GeminiPredictionPayload(parsed.overallConfidence(), normalizedItems);
    }
}
