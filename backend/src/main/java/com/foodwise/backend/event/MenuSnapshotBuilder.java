package com.foodwise.backend.event;

import com.foodwise.backend.dish.Dish;
import com.foodwise.backend.event.dto.OtherCategoryCountsDto;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds deterministic planned and actual menu snapshot JSON maps.
 */
@Component
public class MenuSnapshotBuilder {

    public Map<String, Object> toCountsMap(OtherCategoryCountsDto counts) {
        Map<String, Object> normalized = new LinkedHashMap<>();
        normalized.put("starterCount", counts != null && counts.starterCount() != null ? counts.starterCount() : 0);
        normalized.put("dessertCount", counts != null && counts.dessertCount() != null ? counts.dessertCount() : 0);
        normalized.put("beverageCount", counts != null && counts.beverageCount() != null ? counts.beverageCount() : 0);
        normalized.put("saladCount", counts != null && counts.saladCount() != null ? counts.saladCount() : 0);
        normalized.put("accompanimentCount", counts != null && counts.accompanimentCount() != null ? counts.accompanimentCount() : 0);
        normalized.put("otherCount", counts != null && counts.otherCount() != null ? counts.otherCount() : 0);
        return normalized;
    }

    public OtherCategoryCountsDto fromCountsMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        return new OtherCategoryCountsDto(
                asInt(map.get("starterCount")),
                asInt(map.get("dessertCount")),
                asInt(map.get("beverageCount")),
                asInt(map.get("saladCount")),
                asInt(map.get("accompanimentCount")),
                asInt(map.get("otherCount"))
        );
    }

    @SuppressWarnings("unchecked")
    public OtherCategoryCountsDto extractOtherCategoryCounts(Map<String, Object> snapshot) {
        if (snapshot == null) {
            return null;
        }
        Object counts = snapshot.get("otherCategoryCounts");
        if (counts instanceof Map<?, ?> m) {
            return fromCountsMap((Map<String, Object>) m);
        }
        return null;
    }

    public Map<String, Object> buildPlannedSnapshot(
            List<EventDish> eventDishes,
            Map<Long, Dish> dishesById,
            OtherCategoryCountsDto otherCategoryCounts) {
        List<Map<String, Object>> dishEntries = eventDishes.stream()
                .filter(ed -> ed.getServingStatus() != DishServingStatus.REMOVED && !ed.isAddedAfterPrediction())
                .sorted(Comparator.comparing(EventDish::getDishId))
                .map(ed -> {
                    Dish d = dishesById.get(ed.getDishId());
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("dishId", ed.getDishId());
                    entry.put("dishName", d != null ? d.getName() : null);
                    entry.put("foodType", d != null ? d.getFoodType().name() : null);
                    entry.put("unit", ed.getUnit().name());
                    entry.put("plannedPortionQty", ed.getPlannedPortionQty());
                    return entry;
                })
                .toList();

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("mainCourseDishes", dishEntries);
        snapshot.put("otherCategoryCounts", toCountsMap(otherCategoryCounts));
        return snapshot;
    }

    public Map<String, Object> buildActualSnapshot(
            List<EventDish> eventDishes,
            Map<Long, Dish> dishesById,
            OtherCategoryCountsDto actualOtherCategoryCounts) {
        List<Map<String, Object>> dishEntries = eventDishes.stream()
                .filter(ed -> ed.getServingStatus() != DishServingStatus.REMOVED)
                .sorted(Comparator.comparing(EventDish::getDishId))
                .map(ed -> {
                    Dish d = dishesById.get(ed.getDishId());
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("eventDishId", ed.getId());
                    entry.put("dishId", ed.getDishId());
                    entry.put("dishName", d != null ? d.getName() : null);
                    entry.put("servingStatus", ed.getServingStatus().name());
                    entry.put("unit", ed.getUnit().name());
                    entry.put("addedAfterPrediction", ed.isAddedAfterPrediction());
                    return entry;
                })
                .toList();

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("mainCourseDishes", dishEntries);
        snapshot.put("otherCategoryCounts", toCountsMap(actualOtherCategoryCounts));
        return snapshot;
    }

    private Integer asInt(Object val) {
        if (val instanceof Number n) {
            return n.intValue();
        }
        return 0;
    }
}
