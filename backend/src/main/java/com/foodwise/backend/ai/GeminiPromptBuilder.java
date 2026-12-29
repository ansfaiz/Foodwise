package com.foodwise.backend.ai;

import com.foodwise.backend.dish.Dish;
import com.foodwise.backend.event.Event;
import com.foodwise.backend.event.EventDish;
import com.foodwise.backend.history.HistoricalConsumptionRecord;
import com.foodwise.backend.history.HistoricalRetrievalService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GeminiPromptBuilder {

    private final ObjectMapper objectMapper;

    public String buildPrompt(
            Event event,
            List<EventDish> plannedDishes,
            Map<Long, Dish> dishesById,
            HistoricalRetrievalService.RetrievalResult history) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event", Map.of(
                "eventId", event.getId(),
                "name", event.getName(),
                "eventDate", event.getEventDate().toString(),
                "eventType", event.getEventType().name(),
                "mealType", event.getMealType().name(),
                "servingStyle", event.getServingStyle().name(),
                "isFestivalOrHoliday", event.isFestivalOrHoliday(),
                "expectedGuestCount", event.getExpectedGuestCount()
        ));
        payload.put("plannedMenuSnapshot", event.getPlannedMenuSnapshot());
        payload.put("predictionBasis", history.predictionBasis().name());

        List<Map<String, Object>> dishContexts = plannedDishes.stream()
                .map(ed -> {
                    Dish d = dishesById.get(ed.getDishId());
                    HistoricalRetrievalService.DishHistorySummary summary = history.byDishId().get(ed.getDishId());
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("eventDishId", ed.getId());
                    item.put("dishId", ed.getDishId());
                    item.put("dishName", d != null ? d.getName() : "Dish-" + ed.getDishId());
                    item.put("foodType", d != null ? d.getFoodType().name() : null);
                    item.put("unit", ed.getUnit().name());
                    item.put("plannedPortionQty", ed.getPlannedPortionQty());
                    if (summary != null) {
                        item.put("historyCount", summary.recordCount());
                        item.put("avgConsumedPerGuest", summary.avgConsumedPerGuest());
                        item.put("medianConsumedPerGuest", summary.medianConsumedPerGuest());
                        item.put("recentEvents", summary.records().stream().map(this::toHistorySummary).toList());
                    }
                    return item;
                })
                .toList();
        payload.put("mainCourseDishes", dishContexts);

        String jsonContext = objectMapper.writeValueAsString(payload);
        return """
                You are FoodWise, a culinary consumption forecasting assistant.
                Predict total consumption for each Main Course dish for the upcoming event.
                Return ONLY a valid JSON object matching this schema:
                {
                  "overallConfidence": "LOW" | "MEDIUM" | "HIGH",
                  "items": [
                    {
                      "eventDishId": <number>,
                      "dishId": <number>,
                      "estimatedConsumption": <non-negative number in the dish's canonical unit>,
                      "unit": "KG" | "L" | "PIECE",
                      "confidence": "LOW" | "MEDIUM" | "HIGH",
                      "reasoning": "<concise explanation>",
                      "assumptions": ["<string>"]
                    }
                  ]
                }
                Include exactly one item for every dish in mainCourseDishes, preserving eventDishId, dishId, and unit.
                Input context:
                """ + jsonContext;
    }

    private Map<String, Object> toHistorySummary(HistoricalConsumptionRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("eventDate", r.getEventDate().toString());
        m.put("eventType", r.getEventType().name());
        m.put("mealType", r.getMealType().name());
        m.put("actualGuestCount", r.getActualGuestCount());
        m.put("actualConsumedQuantity", r.getActualConsumedQuantity());
        m.put("actualConsumedPerGuest", r.getActualConsumedPerGuest());
        return m;
    }
}
