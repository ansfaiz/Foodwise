package com.foodwise.backend.prediction;

import com.foodwise.backend.ai.GeminiPromptBuilder;
import com.foodwise.backend.dish.Dish;
import com.foodwise.backend.dish.DishRepository;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.Event;
import com.foodwise.backend.event.EventDish;
import com.foodwise.backend.event.EventDishRepository;
import com.foodwise.backend.event.EventRepository;
import com.foodwise.backend.event.EventStatus;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import com.foodwise.backend.history.HistoricalRetrievalService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class PredictionInputAssembler {

    private final EventRepository eventRepository;
    private final EventDishRepository eventDishRepository;
    private final DishRepository dishRepository;
    private final HistoricalRetrievalService historicalRetrievalService;
    private final GeminiPromptBuilder geminiPromptBuilder;

    public record PredictionInput(
            Long organizationId,
            Long userId,
            Long eventId,
            Integer expectedGuestCountSnapshot,
            Map<String, Object> plannedMenuSnapshot,
            Instant plannedSnapshotCapturedAt,
            List<EventDish> plannedDishes,
            HistoricalRetrievalService.RetrievalResult historyResult,
            String prompt
    ) {
    }

    @Transactional(readOnly = true)
    public PredictionInput assemble(Long eventId, Long orgId, Long userId) {
        Event event = eventRepository.findByIdAndOrganizationId(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));

        if (event.getFeedbackRevision() > 0 || event.getStatus() == EventStatus.COMPLETED
                || event.getStatus() == EventStatus.CANCELLED) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.INVALID_EVENT_STATE,
                    "Predictions cannot be generated once feedback has started or event is completed/cancelled.");
        }

        List<EventDish> plannedDishes = eventDishRepository.findByEventIdAndOrganizationIdOrderByIdAsc(eventId, orgId)
                .stream()
                .filter(ed -> ed.getServingStatus() != DishServingStatus.REMOVED)
                .toList();

        if (plannedDishes.isEmpty()) {
            throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                    "At least one active Main Course dish is required to generate a prediction.");
        }

        List<Long> dishIds = plannedDishes.stream().map(EventDish::getDishId).distinct().toList();
        Map<Long, Dish> dishesById = dishRepository.findByOrganizationIdAndIdIn(orgId, dishIds).stream()
                .collect(Collectors.toMap(Dish::getId, Function.identity()));

        HistoricalRetrievalService.RetrievalResult historyResult =
                historicalRetrievalService.retrieveForEvent(event, plannedDishes);

        String prompt = geminiPromptBuilder.buildPrompt(event, plannedDishes, dishesById, historyResult);

        return new PredictionInput(
                orgId,
                userId,
                eventId,
                event.getExpectedGuestCount(),
                event.getPlannedMenuSnapshot(),
                event.getPlannedSnapshotCapturedAt(),
                plannedDishes,
                historyResult,
                prompt
        );
    }
}
