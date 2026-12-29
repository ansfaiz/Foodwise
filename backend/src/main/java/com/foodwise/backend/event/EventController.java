package com.foodwise.backend.event;

import com.foodwise.backend.event.dto.AddEventDishesRequest;
import com.foodwise.backend.event.dto.AddEventDishesResponse;
import com.foodwise.backend.event.dto.EventDetailResponse;
import com.foodwise.backend.event.dto.EventPageResponse;
import com.foodwise.backend.event.dto.EventUpsertRequest;
import com.foodwise.backend.event.dto.RemoveEventDishResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;

    @GetMapping
    public ResponseEntity<EventPageResponse> listEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(eventService.listEvents(page, size));
    }

    @PostMapping
    public ResponseEntity<EventDetailResponse> createEvent(@Valid @RequestBody EventUpsertRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.createEvent(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventDetailResponse> getEvent(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.getEvent(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EventDetailResponse> updateEvent(
            @PathVariable Long id,
            @Valid @RequestBody EventUpsertRequest request) {
        return ResponseEntity.ok(eventService.updateEvent(id, request));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<EventDetailResponse> cancelEvent(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.cancelEvent(id));
    }

    @PostMapping("/{id}/dishes")
    public ResponseEntity<AddEventDishesResponse> addDishes(
            @PathVariable Long id,
            @Valid @RequestBody AddEventDishesRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.addDishes(id, request));
    }

    @DeleteMapping("/{id}/dishes/{eventDishId}")
    public ResponseEntity<RemoveEventDishResponse> removeDish(
            @PathVariable Long id,
            @PathVariable Long eventDishId) {
        return ResponseEntity.ok(eventService.removeDish(id, eventDishId));
    }
}
