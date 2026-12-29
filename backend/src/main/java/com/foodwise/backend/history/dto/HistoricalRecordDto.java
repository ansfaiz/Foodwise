package com.foodwise.backend.history.dto;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.dish.DishCategory;
import com.foodwise.backend.dish.FoodType;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.EventType;
import com.foodwise.backend.event.MealType;
import com.foodwise.backend.event.ServingStyle;
import com.foodwise.backend.history.FeatureSource;
import com.foodwise.backend.history.HistoricalConsumptionRecord;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record HistoricalRecordDto(
        Long id,
        Long eventId,
        Long dishId,
        Long eventDishId,
        Long predictionId,
        Long predictionItemId,
        Integer predictionVersion,
        FeatureSource featureSource,
        Instant featuresCapturedAt,
        Instant featuresCutoffAt,
        boolean featuresVerifiedPreEvent,
        LocalDate eventDate,
        Short dayOfWeek,
        Short monthOfYear,
        EventType eventType,
        MealType mealType,
        ServingStyle servingStyle,
        boolean isFestivalOrHoliday,
        DishCategory dishCategory,
        FoodType foodType,
        List<String> tasteTags,
        CanonicalUnit canonicalUnit,
        Integer expectedGuestCount,
        Integer actualGuestCount,
        Integer guestCountVariance,
        Map<String, Object> plannedMenuSnapshot,
        Map<String, Object> actualMenuSnapshot,
        boolean addedAfterPrediction,
        DishServingStatus servingStatus,
        BigDecimal predictedConsumptionQty,
        BigDecimal preparedQuantity,
        BigDecimal actualConsumedQuantity,
        BigDecimal leftoverQuantity,
        BigDecimal signedPredictionError,
        BigDecimal absoluteError,
        BigDecimal absolutePercentageError,
        BigDecimal actualConsumedPerGuest,
        BigDecimal wasteRatio,
        BigDecimal unaccountedQuantity,
        List<String> dataQualityFlags,
        boolean isMlEligible,
        Integer feedbackRevision,
        Instant feedbackSubmittedAt
) {
    public static HistoricalRecordDto from(HistoricalConsumptionRecord r) {
        return new HistoricalRecordDto(
                r.getId(),
                r.getEventId(),
                r.getDishId(),
                r.getEventDishId(),
                r.getPredictionId(),
                r.getPredictionItemId(),
                r.getPredictionVersion(),
                r.getFeatureSource(),
                r.getFeaturesCapturedAt(),
                r.getFeaturesCutoffAt(),
                r.isFeaturesVerifiedPreEvent(),
                r.getEventDate(),
                r.getDayOfWeek(),
                r.getMonthOfYear(),
                r.getEventType(),
                r.getMealType(),
                r.getServingStyle(),
                r.isFestivalOrHoliday(),
                r.getDishCategory(),
                r.getFoodType(),
                r.getTasteTags(),
                r.getCanonicalUnit(),
                r.getExpectedGuestCount(),
                r.getActualGuestCount(),
                r.getGuestCountVariance(),
                r.getPlannedMenuSnapshot(),
                r.getActualMenuSnapshot(),
                r.isAddedAfterPrediction(),
                r.getServingStatus(),
                r.getPredictedConsumptionQty(),
                r.getPreparedQuantity(),
                r.getActualConsumedQuantity(),
                r.getLeftoverQuantity(),
                r.getSignedPredictionError(),
                r.getAbsoluteError(),
                r.getAbsolutePercentageError(),
                r.getActualConsumedPerGuest(),
                r.getWasteRatio(),
                r.getUnaccountedQuantity(),
                r.getDataQualityFlags(),
                r.isMlEligible(),
                r.getFeedbackRevision(),
                r.getFeedbackSubmittedAt()
        );
    }
}
