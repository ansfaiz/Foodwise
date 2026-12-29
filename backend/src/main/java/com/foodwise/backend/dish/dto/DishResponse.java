package com.foodwise.backend.dish.dto;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.dish.Dish;
import com.foodwise.backend.dish.DishCategory;
import com.foodwise.backend.dish.FoodType;

import java.math.BigDecimal;
import java.util.List;

public record DishResponse(
        Long id,
        String name,
        DishCategory category,
        FoodType foodType,
        List<String> tasteTags,
        CanonicalUnit defaultUnit,
        BigDecimal standardPortionQty,
        String description,
        boolean active
) {
    public static DishResponse from(Dish dish) {
        return new DishResponse(
                dish.getId(),
                dish.getName(),
                dish.getCategory(),
                dish.getFoodType(),
                dish.getTasteTags(),
                dish.getDefaultUnit(),
                dish.getStandardPortionQty(),
                dish.getDescription(),
                dish.isActive()
        );
    }
}
