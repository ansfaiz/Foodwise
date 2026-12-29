package com.foodwise.backend.feedback;

import com.foodwise.backend.common.db.TransactionLockHelper;
import com.foodwise.backend.common.tenant.AuthenticatedTenant;
import com.foodwise.backend.common.tenant.TenantContextService;
import com.foodwise.backend.common.util.UnitConversionUtil;
import com.foodwise.backend.dish.Dish;
import com.foodwise.backend.dish.DishRepository;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.Event;
import com.foodwise.backend.event.EventDish;
import com.foodwise.backend.event.EventDishRepository;
import com.foodwise.backend.event.EventRepository;
import com.foodwise.backend.event.EventStatus;
import com.foodwise.backend.event.MenuSnapshotBuilder;
import com.foodwise.backend.event.dto.OtherCategoryCountsDto;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import com.foodwise.backend.feedback.dto.FeedbackPatchRequest;
import com.foodwise.backend.feedback.dto.FeedbackResponse;
import com.foodwise.backend.history.HistoricalConsumptionRecordRepository;
import com.foodwise.backend.history.HistoricalRecordSyncService;
import com.foodwise.backend.prediction.Prediction;
import com.foodwise.backend.prediction.PredictionItem;
import com.foodwise.backend.prediction.PredictionItemRepository;
import com.foodwise.backend.prediction.PredictionRepository;
import com.foodwise.backend.prediction.PredictionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FeedbackService {

    private final EventRepository eventRepository;
    private final EventDishRepository eventDishRepository;
    private final DishRepository dishRepository;
    private final PredictionRepository predictionRepository;
    private final PredictionItemRepository predictionItemRepository;
    private final HistoricalConsumptionRecordRepository hcrRepository;
    private final HistoricalRecordSyncService historicalRecordSyncService;
    private final MenuSnapshotBuilder menuSnapshotBuilder;
    private final UnitConversionUtil unitConversionUtil;
    private final TenantContextService tenantContextService;
    private final TransactionLockHelper transactionLockHelper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public FeedbackResponse getFeedback(Long eventId) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        Event event = eventRepository.findByIdAndOrganizationId(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));
        List<EventDish> eventDishes = eventDishRepository.findByEventIdAndOrganizationIdOrderByIdAsc(eventId, orgId);
        return toResponse(event, eventDishes);
    }

    @Transactional
    public FeedbackResponse submitFeedback(Long eventId, FeedbackPatchRequest request) {
        AuthenticatedTenant tenant = tenantContextService.requireCurrentTenant();
        Long orgId = tenant.organizationId();

        transactionLockHelper.setLockTimeout();
        Event event = eventRepository.lockByIdAndOrg(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));

        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.INVALID_EVENT_STATE,
                    "Feedback cannot be submitted for a CANCELLED event.");
        }

        if (!Objects.equals(request.getExpectedFeedbackRevision(), event.getFeedbackRevision())) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.FEEDBACK_REVISION_CONFLICT,
                    "Feedback changed since it was loaded.",
                    Map.of("currentRevision", event.getFeedbackRevision()));
        }

        List<Map<String, Object>> changes = new ArrayList<>();

        // 1. Validate & lock lineage (Section 9.1)
        if (event.getFeedbackRevision() == 0) {
            if (!request.isActualGuestCountPresent() && !request.isActualOtherCategoryCountsPresent()
                    && !request.isFeedbackNotesPresent() && !request.isDishOutcomesPresent()) {
                throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                        "First feedback must include at least one feedback field or dish outcome.");
            }
            boolean hasSuccessPred = predictionRepository.existsByEventIdAndOrganizationIdAndStatus(
                    eventId, orgId, PredictionStatus.SUCCESS);
            if (hasSuccessPred) {
                if (!request.isPredictionIdPresent() || request.getPredictionId() == null) {
                    throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.PREDICTION_ID_REQUIRED,
                            "predictionId is required because this event has a successful prediction.");
                }
                Prediction pred = predictionRepository.findByIdAndEventIdAndOrganizationId(
                                request.getPredictionId(), eventId, orgId)
                        .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                                "Referenced prediction not found for this event."));
                if (pred.getStatus() != PredictionStatus.SUCCESS) {
                    throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                            "Feedback lineage cannot point to a FAILED prediction.");
                }
                event.setFeedbackPredictionId(pred.getId());
            } else {
                if (request.isPredictionIdPresent() && request.getPredictionId() != null) {
                    throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.PREDICTION_ID_NOT_ALLOWED,
                            "predictionId is not allowed because this event has no successful prediction.");
                }
            }
        } else {
            if (event.getFeedbackPredictionId() != null) {
                if (request.isPredictionIdPresent() && (request.getPredictionId() == null
                        || !request.getPredictionId().equals(event.getFeedbackPredictionId()))) {
                    throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.LINEAGE_LOCKED,
                            "Feedback prediction lineage is locked.");
                }
            } else {
                if (request.isPredictionIdPresent() && request.getPredictionId() != null) {
                    throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.LINEAGE_LOCKED,
                            "Feedback lineage is permanently locked to no prediction.");
                }
            }
        }

        // 2. Patch event-level fields
        if (request.isActualGuestCountPresent()) {
            if (request.getActualGuestCount() == null && event.getActualGuestCount() != null) {
                throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                        "actualGuestCount cannot be cleared once set.");
            }
            if (!Objects.equals(event.getActualGuestCount(), request.getActualGuestCount())) {
                changes.add(changeEntry(null, "actualGuestCount",
                        event.getActualGuestCount(), request.getActualGuestCount()));
                event.setActualGuestCount(request.getActualGuestCount());
            }
        }

        if (request.isFeedbackNotesPresent()) {
            String notes = request.getFeedbackNotes() != null ? request.getFeedbackNotes().trim() : null;
            if (!Objects.equals(event.getFeedbackNotes(), notes)) {
                changes.add(changeEntry(null, "feedbackNotes", event.getFeedbackNotes(), notes));
                event.setFeedbackNotes(notes);
            }
        }

        List<EventDish> eventDishes = eventDishRepository.findByEventIdAndOrganizationIdOrderByIdAsc(eventId, orgId);
        Map<Long, EventDish> edById = eventDishes.stream()
                .collect(Collectors.toMap(EventDish::getId, Function.identity()));
        Map<Long, Dish> dishesById = loadDishesMap(orgId, eventDishes);

        // 3. Patch dish outcomes (Section 9.2, 9.4, 9.5)
        if (request.isDishOutcomesPresent() && request.getDishOutcomes() != null) {
            Set<Long> hcrDishIds = hcrRepository.findByEventIdAndOrganizationId(eventId, orgId).stream()
                    .map(h -> h.getEventDishId())
                    .collect(Collectors.toSet());

            for (FeedbackPatchRequest.DishOutcomePatch patch : request.getDishOutcomes()) {
                EventDish ed = edById.get(patch.getEventDishId());
                if (ed == null) {
                    throw new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                            "EventDish not found: " + patch.getEventDishId());
                }

                if (patch.isServingStatusPresent()) {
                    if (patch.getServingStatus() == null) {
                        throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.INVALID_SERVING_STATE,
                                "servingStatus cannot be null.");
                    }
                    if (patch.getServingStatus() == DishServingStatus.PLANNED && hcrDishIds.contains(ed.getId())) {
                        throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.INVALID_SERVING_STATE,
                                "A dish with an HCR record cannot revert to PLANNED.");
                    }
                    if (ed.getServingStatus() != patch.getServingStatus()) {
                        changes.add(changeEntry(ed.getId(), "servingStatus",
                                ed.getServingStatus().name(), patch.getServingStatus().name()));
                        ed.setServingStatus(patch.getServingStatus());
                    }
                }

                String unitStr = patch.isUnitPresent() ? patch.getUnit() : null;
                if (patch.isUnitPresent() && unitStr == null) {
                    throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.UNIT_MISMATCH,
                            "unit cannot be null.");
                }

                if (patch.isPreparedQuantityPresent()) {
                    BigDecimal val = unitConversionUtil.toCanonical(patch.getPreparedQuantity(), unitStr, ed.getUnit());
                    if (!Objects.equals(ed.getPreparedQuantity(), val)) {
                        changes.add(changeEntry(ed.getId(), "preparedQuantity", ed.getPreparedQuantity(), val));
                        ed.setPreparedQuantity(val);
                    }
                }
                if (patch.isActualConsumedQuantityPresent()) {
                    BigDecimal val = unitConversionUtil.toCanonical(patch.getActualConsumedQuantity(), unitStr, ed.getUnit());
                    if (!Objects.equals(ed.getActualConsumedQuantity(), val)) {
                        changes.add(changeEntry(ed.getId(), "actualConsumedQuantity", ed.getActualConsumedQuantity(), val));
                        ed.setActualConsumedQuantity(val);
                    }
                }
                if (patch.isLeftoverQuantityPresent()) {
                    BigDecimal val = unitConversionUtil.toCanonical(patch.getLeftoverQuantity(), unitStr, ed.getUnit());
                    if (!Objects.equals(ed.getLeftoverQuantity(), val)) {
                        changes.add(changeEntry(ed.getId(), "leftoverQuantity", ed.getLeftoverQuantity(), val));
                        ed.setLeftoverQuantity(val);
                    }
                }
                if (patch.isOutcomeNotesPresent()) {
                    String notes = patch.getOutcomeNotes() != null ? patch.getOutcomeNotes().trim() : null;
                    if (!Objects.equals(ed.getOutcomeNotes(), notes)) {
                        changes.add(changeEntry(ed.getId(), "outcomeNotes", ed.getOutcomeNotes(), notes));
                        ed.setOutcomeNotes(notes);
                    }
                }

                validateDishState(ed);
            }
        }

        // 4. Derive addedAfterPrediction under locked lineage (Section 9.3)
        applyLockedAddedAfterPrediction(event, eventDishes);

        // 5. Handle actualOtherCategoryCounts & actualMenuSnapshot
        OtherCategoryCountsDto currentActualCounts = menuSnapshotBuilder.extractOtherCategoryCounts(event.getActualMenuSnapshot());
        OtherCategoryCountsDto nextActualCounts = request.isActualOtherCategoryCountsPresent()
                ? request.getActualOtherCategoryCounts()
                : currentActualCounts;

        if (request.isActualOtherCategoryCountsPresent() && nextActualCounts == null
                && event.getStatus() == EventStatus.COMPLETED) {
            throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                    "actualOtherCategoryCounts cannot be cleared on a COMPLETED event.");
        }

        if (nextActualCounts != null) {
            Map<String, Object> newActualSnapshot = menuSnapshotBuilder.buildActualSnapshot(
                    eventDishes, dishesById, nextActualCounts);
            if (!Objects.equals(event.getActualMenuSnapshot(), newActualSnapshot)) {
                if (request.isActualOtherCategoryCountsPresent()) {
                    changes.add(changeEntry(null, "actualOtherCategoryCounts", currentActualCounts, nextActualCounts));
                }
                event.setActualMenuSnapshot(newActualSnapshot);
            }
        }

        // 6. Evaluate completion (Section 9.6)
        boolean allResolved = !eventDishes.isEmpty() && eventDishes.stream().allMatch(this::isResolved);
        if (event.getStatus() == EventStatus.COMPLETED && !allResolved) {
            throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.INVALID_SERVING_STATE,
                    "Corrections on a COMPLETED event cannot leave any dish unresolved.");
        }
        boolean canComplete = event.getActualGuestCount() != null
                && event.getActualMenuSnapshot() != null
                && allResolved;
        if (canComplete && event.getStatus() != EventStatus.COMPLETED) {
            event.setStatus(EventStatus.COMPLETED);
            changes.add(changeEntry(null, "status", event.getStatus().name(), EventStatus.COMPLETED.name()));
        }

        if (changes.isEmpty() && event.getFeedbackRevision() > 0) {
            return toResponse(event, eventDishes);
        }

        // 7. Increment revision & saveAndFlush event BEFORE HCR sync
        Instant now = clock.instant();
        int newRev = event.getFeedbackRevision() + 1;
        event.setFeedbackRevision(newRev);
        event.setFeedbackSubmittedAt(now);

        List<Map<String, Object>> history = new ArrayList<>(event.getFeedbackRevisionHistory());
        Map<String, Object> revEntry = new LinkedHashMap<>();
        revEntry.put("revision", newRev);
        revEntry.put("revisedAt", now.toString());
        revEntry.put("revisedByUserId", tenant.userId());
        revEntry.put("changes", changes);
        history.add(revEntry);
        event.setFeedbackRevisionHistory(history);

        eventRepository.saveAndFlush(event);
        eventDishRepository.saveAllAndFlush(eventDishes);

        if (event.getActualGuestCount() != null) {
            historicalRecordSyncService.syncForEvent(event, eventDishes, dishesById);
        }

        return toResponse(event, eventDishes);
    }

    private void applyLockedAddedAfterPrediction(Event event, List<EventDish> eventDishes) {
        if (event.getFeedbackPredictionId() == null) {
            for (EventDish ed : eventDishes) {
                ed.setAddedAfterPrediction(ed.isUnplanned());
            }
            return;
        }
        Set<Long> predictedEventDishIds = predictionItemRepository
                .findByPredictionIdAndOrganizationIdOrderByIdAsc(event.getFeedbackPredictionId(), event.getOrganizationId())
                .stream()
                .map(PredictionItem::getEventDishId)
                .collect(Collectors.toSet());

        for (EventDish ed : eventDishes) {
            boolean addedAfter = !predictedEventDishIds.contains(ed.getId())
                    && ed.getServingStatus() != DishServingStatus.REMOVED;
            ed.setAddedAfterPrediction(addedAfter);
        }
    }

    private void validateDishState(EventDish ed) {
        switch (ed.getServingStatus()) {
            case PLANNED -> {
                if (ed.getPreparedQuantity() != null || ed.getActualConsumedQuantity() != null
                        || ed.getLeftoverQuantity() != null) {
                    throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.INVALID_SERVING_STATE,
                            "PLANNED dish cannot have outcome quantities.");
                }
            }
            case REMOVED -> {
                if (ed.getPreparedQuantity() != null || ed.getActualConsumedQuantity() != null
                        || ed.getLeftoverQuantity() != null) {
                    throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.INVALID_SERVING_STATE,
                            "REMOVED dish cannot have prepared, consumed, or leftover quantities.");
                }
            }
            case NEVER_SERVED -> {
                if (ed.getActualConsumedQuantity() != null) {
                    throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.INVALID_SERVING_STATE,
                            "NEVER_SERVED dish cannot have actualConsumedQuantity.");
                }
            }
            case SERVED -> {
                // Any combination of prepared, consumed, leftover (all non-negative) is valid
            }
        }
    }

    private boolean isResolved(EventDish ed) {
        return ed.getServingStatus() == DishServingStatus.REMOVED
                || ed.getServingStatus() == DishServingStatus.NEVER_SERVED
                || (ed.getServingStatus() == DishServingStatus.SERVED && ed.getActualConsumedQuantity() != null);
    }

    private Map<Long, Dish> loadDishesMap(Long orgId, List<EventDish> eventDishes) {
        if (eventDishes.isEmpty()) {
            return Map.of();
        }
        List<Long> dishIds = eventDishes.stream().map(EventDish::getDishId).distinct().toList();
        return dishRepository.findByOrganizationIdAndIdIn(orgId, dishIds).stream()
                .collect(Collectors.toMap(Dish::getId, Function.identity()));
    }

    private Map<String, Object> changeEntry(Long eventDishId, String field, Object from, Object to) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (eventDishId != null) {
            m.put("eventDishId", eventDishId);
        }
        m.put("field", field);
        m.put("from", from);
        m.put("to", to);
        return m;
    }

    private FeedbackResponse toResponse(Event event, List<EventDish> eventDishes) {
        List<FeedbackResponse.DishOutcomeDto> outcomes = eventDishes.stream()
                .map(ed -> new FeedbackResponse.DishOutcomeDto(
                        ed.getId(),
                        ed.getDishId(),
                        ed.getServingStatus(),
                        ed.getUnit(),
                        ed.isAddedAfterPrediction(),
                        ed.getPreparedQuantity(),
                        ed.getActualConsumedQuantity(),
                        ed.getLeftoverQuantity(),
                        ed.getOutcomeNotes()
                ))
                .toList();

        return new FeedbackResponse(
                event.getId(),
                event.getStatus(),
                event.getFeedbackRevision(),
                event.getFeedbackPredictionId(),
                event.getActualGuestCount(),
                menuSnapshotBuilder.extractOtherCategoryCounts(event.getActualMenuSnapshot()),
                event.getFeedbackSubmittedAt(),
                event.getFeedbackNotes(),
                outcomes,
                event.getFeedbackRevisionHistory()
        );
    }
}
