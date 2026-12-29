package com.foodwise.backend.event;

import com.foodwise.backend.common.db.TransactionLockHelper;
import com.foodwise.backend.common.tenant.AuthenticatedTenant;
import com.foodwise.backend.common.tenant.TenantContextService;
import com.foodwise.backend.dish.Dish;
import com.foodwise.backend.dish.DishRepository;
import com.foodwise.backend.event.dto.AddEventDishesRequest;
import com.foodwise.backend.event.dto.AddEventDishesResponse;
import com.foodwise.backend.event.dto.EventDetailResponse;
import com.foodwise.backend.event.dto.EventPageResponse;
import com.foodwise.backend.event.dto.EventSummaryResponse;
import com.foodwise.backend.event.dto.EventUpsertRequest;
import com.foodwise.backend.event.dto.RemoveEventDishResponse;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import com.foodwise.backend.prediction.PredictionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;
    private final EventDishRepository eventDishRepository;
    private final DishRepository dishRepository;
    private final PredictionRepository predictionRepository;
    private final MenuSnapshotBuilder menuSnapshotBuilder;
    private final TenantContextService tenantContextService;
    private final TransactionLockHelper transactionLockHelper;
    private final Clock clock;

    @Transactional
    public EventDetailResponse createEvent(EventUpsertRequest request) {
        AuthenticatedTenant tenant = tenantContextService.requireCurrentTenant();
        rejectDisallowedMenuFields(request);

        Instant now = clock.instant();
        Map<String, Object> plannedSnapshot = menuSnapshotBuilder.buildPlannedSnapshot(
                List.of(), Map.of(), request.plannedOtherCategoryCounts());

        Event event = Event.builder()
                .organizationId(tenant.organizationId())
                .createdByUserId(tenant.userId())
                .name(request.name().trim())
                .eventDate(request.eventDate())
                .eventType(request.eventType())
                .mealType(request.mealType())
                .servingStyle(request.servingStyle())
                .festivalOrHoliday(request.isFestivalOrHoliday())
                .expectedGuestCount(request.expectedGuestCount())
                .status(EventStatus.PLANNED)
                .notes(request.notes() != null ? request.notes().trim() : null)
                .plannedMenuSnapshot(plannedSnapshot)
                .plannedSnapshotCapturedAt(now)
                .feedbackRevision(0)
                .build();

        Event saved = eventRepository.save(event);
        return toDetailResponse(saved, List.of(), Map.of());
    }

    @Transactional(readOnly = true)
    public EventPageResponse listEvents(int page, int size) {
        if (page < 0 || size < 1 || size > 500) {
            throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                    "page must be >= 0 and size must be between 1 and 500.");
        }
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        PageRequest pageable = PageRequest.of(page, size,
                Sort.by(Sort.Order.desc("eventDate"), Sort.Order.desc("id")));
        Page<Event> result = eventRepository.findByOrganizationId(orgId, pageable);
        return new EventPageResponse(
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.getContent().stream().map(EventSummaryResponse::from).toList()
        );
    }

    @Transactional(readOnly = true)
    public EventDetailResponse getEvent(Long eventId) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        Event event = eventRepository.findByIdAndOrganizationId(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));
        List<EventDish> eventDishes = eventDishRepository.findByEventIdAndOrganizationIdOrderByIdAsc(eventId, orgId);
        Map<Long, Dish> dishesById = loadDishesMap(orgId, eventDishes);
        return toDetailResponse(event, eventDishes, dishesById);
    }

    @Transactional
    public EventDetailResponse updateEvent(Long eventId, EventUpsertRequest request) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        rejectDisallowedMenuFields(request);

        transactionLockHelper.setLockTimeout();
        Event event = eventRepository.lockByIdAndOrg(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));

        if (event.getFeedbackRevision() > 0 || event.getStatus() == EventStatus.CANCELLED
                || event.getStatus() == EventStatus.COMPLETED) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.INVALID_EVENT_STATE,
                    "Event cannot be updated after feedback has started or when completed/cancelled.");
        }

        List<EventDish> eventDishes = eventDishRepository.findByEventIdAndOrganizationIdOrderByIdAsc(eventId, orgId);
        Map<Long, Dish> dishesById = loadDishesMap(orgId, eventDishes);

        String trimmedName = request.name().trim();
        String trimmedNotes = request.notes() != null ? request.notes().trim() : null;
        Map<String, Object> newPlannedSnapshot = menuSnapshotBuilder.buildPlannedSnapshot(
                eventDishes, dishesById, request.plannedOtherCategoryCounts());

        boolean identicalBody = Objects.equals(event.getName(), trimmedName)
                && Objects.equals(event.getEventDate(), request.eventDate())
                && event.getEventType() == request.eventType()
                && event.getMealType() == request.mealType()
                && event.getServingStyle() == request.servingStyle()
                && event.isFestivalOrHoliday() == request.isFestivalOrHoliday()
                && Objects.equals(event.getExpectedGuestCount(), request.expectedGuestCount())
                && Objects.equals(event.getNotes(), trimmedNotes)
                && Objects.equals(event.getPlannedMenuSnapshot(), newPlannedSnapshot);

        if (!identicalBody) {
            event.setName(trimmedName);
            event.setEventDate(request.eventDate());
            event.setEventType(request.eventType());
            event.setMealType(request.mealType());
            event.setServingStyle(request.servingStyle());
            event.setFestivalOrHoliday(request.isFestivalOrHoliday());
            event.setExpectedGuestCount(request.expectedGuestCount());
            event.setNotes(trimmedNotes);
            event.setPlannedMenuSnapshot(newPlannedSnapshot);
            event.setPlannedSnapshotCapturedAt(clock.instant());
            event = eventRepository.save(event);
        }

        return toDetailResponse(event, eventDishes, dishesById);
    }

    @Transactional
    public EventDetailResponse cancelEvent(Long eventId) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        transactionLockHelper.setLockTimeout();
        Event event = eventRepository.lockByIdAndOrg(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));

        if (event.getFeedbackRevision() > 0 || event.getStatus() == EventStatus.COMPLETED
                || event.getStatus() == EventStatus.CANCELLED) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.INVALID_EVENT_STATE,
                    "Only PLANNED or PREDICTED events with no feedback can be cancelled.");
        }

        event.setStatus(EventStatus.CANCELLED);
        Event saved = eventRepository.save(event);
        List<EventDish> eventDishes = eventDishRepository.findByEventIdAndOrganizationIdOrderByIdAsc(eventId, orgId);
        return toDetailResponse(saved, eventDishes, loadDishesMap(orgId, eventDishes));
    }

    @Transactional
    public AddEventDishesResponse addDishes(Long eventId, AddEventDishesRequest request) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        for (AddEventDishesRequest.Item item : request.dishes()) {
            if (item.unit() != null) {
                throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                        "unit must not be supplied in request; it is derived from the dish.");
            }
        }

        transactionLockHelper.setLockTimeout();
        Event event = eventRepository.lockByIdAndOrg(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));

        if (event.getStatus() == EventStatus.COMPLETED || event.getStatus() == EventStatus.CANCELLED) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.INVALID_EVENT_STATE,
                    "Cannot modify menu of a COMPLETED or CANCELLED event.");
        }

        boolean hasPrediction = predictionRepository.existsByEventIdAndOrganizationId(eventId, orgId);
        List<AddEventDishesResponse.AddedItem> addedItems = new ArrayList<>();

        for (AddEventDishesRequest.Item item : request.dishes()) {
            Dish dish = dishRepository.findByIdAndOrganizationId(item.dishId(), orgId)
                    .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                            "Dish not found: " + item.dishId()));

            if (!dish.isActive()) {
                throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.DISH_ARCHIVED,
                        "Archived dish cannot be added to an event: " + dish.getId());
            }

            boolean unplannedRequested = Boolean.TRUE.equals(item.unplanned());
            if (unplannedRequested && !hasPrediction) {
                throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                        "unplanned cannot be true before any prediction exists for the event.");
            }

            var existingOpt = eventDishRepository.findByEventIdAndDishIdAndOrganizationId(eventId, dish.getId(), orgId);
            EventDish savedLine;
            if (existingOpt.isPresent()) {
                EventDish existing = existingOpt.get();
                if (existing.getServingStatus() == DishServingStatus.REMOVED && event.getFeedbackRevision() == 0) {
                    existing.setServingStatus(DishServingStatus.PLANNED);
                    existing.setPlannedPortionQty(item.plannedPortionQty());
                    existing.setNotes(item.notes() != null ? item.notes().trim() : null);
                    existing.setAddedAfterPrediction(hasPrediction);
                    existing.setUnplanned(unplannedRequested && hasPrediction);
                    savedLine = eventDishRepository.save(existing);
                } else {
                    throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.DUPLICATE_RESOURCE,
                            "Dish is already on this event: " + dish.getId());
                }
            } else {
                EventDish line = EventDish.builder()
                        .organizationId(orgId)
                        .eventId(eventId)
                        .dishId(dish.getId())
                        .unit(dish.getDefaultUnit())
                        .plannedPortionQty(item.plannedPortionQty())
                        .notes(item.notes() != null ? item.notes().trim() : null)
                        .unplanned(unplannedRequested && hasPrediction)
                        .addedAfterPrediction(hasPrediction)
                        .servingStatus(DishServingStatus.PLANNED)
                        .build();
                savedLine = eventDishRepository.save(line);
            }

            addedItems.add(new AddEventDishesResponse.AddedItem(
                    savedLine.getId(),
                    savedLine.getDishId(),
                    savedLine.getUnit(),
                    savedLine.getServingStatus(),
                    savedLine.isUnplanned(),
                    savedLine.isAddedAfterPrediction()
            ));
        }

        if (!hasPrediction) {
            refreshPlannedSnapshot(event, orgId);
        }

        return new AddEventDishesResponse(eventId, addedItems);
    }

    @Transactional
    public RemoveEventDishResponse removeDish(Long eventId, Long eventDishId) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        transactionLockHelper.setLockTimeout();
        Event event = eventRepository.lockByIdAndOrg(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));

        if (event.getFeedbackRevision() > 0 || event.getStatus() == EventStatus.COMPLETED
                || event.getStatus() == EventStatus.CANCELLED) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.INVALID_EVENT_STATE,
                    "Cannot remove menu dish after feedback has started or when completed/cancelled.");
        }

        EventDish line = eventDishRepository.findByIdAndEventIdAndOrganizationId(eventDishId, eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event dish not found."));

        String outcome;
        if (eventDishRepository.isReferencedByPredictionOrHistory(eventDishId, orgId)) {
            line.setServingStatus(DishServingStatus.REMOVED);
            line.setPreparedQuantity(null);
            line.setActualConsumedQuantity(null);
            line.setLeftoverQuantity(null);
            eventDishRepository.save(line);
            outcome = "MARKED_REMOVED";
        } else {
            eventDishRepository.delete(line);
            eventDishRepository.flush();
            outcome = "DELETED";
        }

        if (!predictionRepository.existsByEventIdAndOrganizationId(eventId, orgId)) {
            refreshPlannedSnapshot(event, orgId);
        }

        return new RemoveEventDishResponse(eventId, eventDishId, outcome);
    }

    private void refreshPlannedSnapshot(Event event, Long orgId) {
        List<EventDish> currentDishes = eventDishRepository.findByEventIdAndOrganizationIdOrderByIdAsc(event.getId(), orgId);
        Map<Long, Dish> dishesById = loadDishesMap(orgId, currentDishes);
        var counts = menuSnapshotBuilder.extractOtherCategoryCounts(event.getPlannedMenuSnapshot());
        event.setPlannedMenuSnapshot(menuSnapshotBuilder.buildPlannedSnapshot(currentDishes, dishesById, counts));
        event.setPlannedSnapshotCapturedAt(clock.instant());
        eventRepository.save(event);
    }

    private void rejectDisallowedMenuFields(EventUpsertRequest request) {
        if (request.mainCourseDishes() != null || request.dishes() != null) {
            throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                    "Event endpoint does not accept mainCourseDishes or dishes; use /api/events/{id}/dishes.");
        }
    }

    private Map<Long, Dish> loadDishesMap(Long orgId, List<EventDish> eventDishes) {
        if (eventDishes.isEmpty()) {
            return Map.of();
        }
        List<Long> dishIds = eventDishes.stream().map(EventDish::getDishId).distinct().toList();
        return dishRepository.findByOrganizationIdAndIdIn(orgId, dishIds).stream()
                .collect(Collectors.toMap(Dish::getId, Function.identity()));
    }

    private EventDetailResponse toDetailResponse(
            Event event, List<EventDish> eventDishes, Map<Long, Dish> dishesById) {
        List<EventDetailResponse.EventDishSummaryDto> dishDtos = eventDishes.stream()
                .map(ed -> {
                    Dish d = dishesById.get(ed.getDishId());
                    return new EventDetailResponse.EventDishSummaryDto(
                            ed.getId(),
                            ed.getDishId(),
                            d != null ? d.getName() : null,
                            ed.getUnit(),
                            ed.getPlannedPortionQty(),
                            ed.getServingStatus(),
                            ed.isUnplanned(),
                            ed.isAddedAfterPrediction(),
                            ed.getNotes()
                    );
                })
                .toList();

        return new EventDetailResponse(
                event.getId(),
                event.getName(),
                event.getEventDate(),
                event.getEventType(),
                event.getMealType(),
                event.getServingStyle(),
                event.isFestivalOrHoliday(),
                event.getExpectedGuestCount(),
                event.getActualGuestCount(),
                event.getStatus(),
                event.getNotes(),
                dishDtos,
                menuSnapshotBuilder.extractOtherCategoryCounts(event.getPlannedMenuSnapshot()),
                menuSnapshotBuilder.extractOtherCategoryCounts(event.getActualMenuSnapshot()),
                event.getFeedbackRevision(),
                event.getFeedbackPredictionId()
        );
    }
}
