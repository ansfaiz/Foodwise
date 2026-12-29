package com.foodwise.backend.dish.dto;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.dish.DishCategory;
import com.foodwise.backend.dish.FoodType;
import com.foodwise.backend.validation.TrimmedSize;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record UpdateDishRequest(
        @NotBlank(message = "Dish name is required")
        @TrimmedSize(min = 1, max = 120, message = "Dish name must be between 1 and 120 characters")
        String name,

        DishCategory category,

        @NotNull(message = "foodType is required")
        FoodType foodType,

        @Size(max = 20, message = "At most 20 taste tags are allowed")
        List<@NotBlank @Size(max = 32) String> tasteTags,

        @NotNull(message = "defaultUnit is required")
        CanonicalUnit defaultUnit,

        @DecimalMin(value = "0.000", message = "standardPortionQty must be non-negative")
        BigDecimal standardPortionQty,

        @Size(max = 500, message = "description must be at most 500 characters")
        String description,

        @NotNull(message = "active is required")
        Boolean active
) {
}
