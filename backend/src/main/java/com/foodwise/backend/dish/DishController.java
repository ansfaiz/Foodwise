package com.foodwise.backend.dish;

import com.foodwise.backend.dish.dto.CreateDishRequest;
import com.foodwise.backend.dish.dto.DishResponse;
import com.foodwise.backend.dish.dto.UpdateDishRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dishes")
@RequiredArgsConstructor
public class DishController {

    private final DishService dishService;

    @PostMapping
    public ResponseEntity<DishResponse> createDish(@Valid @RequestBody CreateDishRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(dishService.createDish(request));
    }

    @GetMapping
    public ResponseEntity<List<DishResponse>> listDishes(@RequestParam(required = false) Boolean active) {
        return ResponseEntity.ok(dishService.listDishes(active));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DishResponse> updateDish(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDishRequest request) {
        return ResponseEntity.ok(dishService.updateDish(id, request));
    }
}
