package com.foodwise.backend.history;

import com.foodwise.backend.dish.Dish;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.Event;
import com.foodwise.backend.event.EventDish;
import com.foodwise.backend.prediction.Prediction;
import com.foodwise.backend.prediction.PredictionItem;
import com.foodwise.backend.prediction.PredictionItemRepository;
import com.foodwise.backend.prediction.PredictionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HistoricalRecordSyncService {

    private final HistoricalConsumptionRecordRepository hcrRepository;
    private final PredictionRepository predictionRepository;
    private final PredictionItemRepository predictionItemRepository;
    private final DerivedMetricsCalculator metricsCalculator;
    private final MlEligibilityEvaluator mlEligibilityEvaluator;

    @Value("${app.timezone:Asia/Kolkata}")
    private String appTimezone;

    public void syncForEvent(Event event, List<EventDish> eventDishes, Map<Long, Dish> dishesById) {
        if (event.getActualGuestCount() == null) {
            return;
        }

        Prediction lockedPrediction = null;
        Map<Long, PredictionItem> itemsByEventDishId = Map.of();
        if (event.getFeedbackPredictionId() != null) {
            lockedPrediction = predictionRepository
                    .findByIdAndEventIdAndOrganizationId(event.getFeedbackPredictionId(), event.getId(), event.getOrganizationId())
                    .orElse(null);
            if (lockedPrediction != null) {
                itemsByEventDishId = predictionItemRepository
                        .findByPredictionIdAndOrganizationIdOrderByIdAsc(lockedPrediction.getId(), event.getOrganizationId())
                        .stream()
                        .collect(Collectors.toMap(PredictionItem::getEventDishId, Function.identity()));
            }
        }

        Instant cutoffAt = event.getEventDate().atStartOfDay(ZoneId.of(appTimezone)).toInstant();
        short dayOfWeek = (short) event.getEventDate().getDayOfWeek().getValue();
        short monthOfYear = (short) event.getEventDate().getMonthValue();

        for (EventDish ed : eventDishes) {
            if (ed.getServingStatus() == DishServingStatus.PLANNED) {
                continue;
            }

            Dish dish = dishesById.get(ed.getDishId());
            PredictionItem predItem = itemsByEventDishId.get(ed.getId());
            boolean usePredictionLineage = lockedPrediction != null
                    && predItem != null
                    && !ed.isAddedAfterPrediction();

            Long predictionId = usePredictionLineage ? lockedPrediction.getId() : null;
            Long predictionItemId = usePredictionLineage ? predItem.getId() : null;
            Integer predictionVersion = usePredictionLineage ? lockedPrediction.getVersion() : null;
            BigDecimal predictedQty = usePredictionLineage ? predItem.getEstimatedConsumption() : null;
            FeatureSource featureSource = usePredictionLineage
                    ? FeatureSource.PREDICTION_SNAPSHOT : FeatureSource.EVENT_AT_FEEDBACK;
            Instant featuresCapturedAt = usePredictionLineage
                    ? lockedPrediction.getGeneratedAt() : event.getPlannedSnapshotCapturedAt();
            Map<String, Object> plannedSnapshot = usePredictionLineage
                    ? lockedPrediction.getPlannedMenuSnapshot() : event.getPlannedMenuSnapshot();
            Integer expectedGuests = usePredictionLineage
                    ? lockedPrediction.getExpectedGuestCountSnapshot() : event.getExpectedGuestCount();
            boolean verifiedPreEvent = featuresCapturedAt.isBefore(cutoffAt);

            DerivedMetricsCalculator.MetricsResult metrics = metricsCalculator.calculate(
                    expectedGuests,
                    event.getActualGuestCount(),
                    predictedQty,
                    ed.getPreparedQuantity(),
                    ed.getActualConsumedQuantity(),
                    ed.getLeftoverQuantity()
            );

            HistoricalConsumptionRecord hcr = hcrRepository
                    .findByEventIdAndDishIdAndOrganizationId(event.getId(), ed.getDishId(), event.getOrganizationId())
                    .orElseGet(() -> HistoricalConsumptionRecord.builder()
                            .organizationId(event.getOrganizationId())
                            .eventId(event.getId())
                            .dishId(ed.getDishId())
                            .eventDishId(ed.getId())
                            .build());

            boolean changed = hcr.getId() == null
                    || !Objects.equals(hcr.getActualGuestCount(), event.getActualGuestCount())
                    || !Objects.equals(hcr.getActualMenuSnapshot(), event.getActualMenuSnapshot())
                    || hcr.getServingStatus() != ed.getServingStatus()
                    || hcr.isAddedAfterPrediction() != ed.isAddedAfterPrediction()
                    || !Objects.equals(hcr.getPreparedQuantity(), ed.getPreparedQuantity())
                    || !Objects.equals(hcr.getActualConsumedQuantity(), ed.getActualConsumedQuantity())
                    || !Objects.equals(hcr.getLeftoverQuantity(), ed.getLeftoverQuantity());

            hcr.setPredictionId(predictionId);
            hcr.setPredictionItemId(predictionItemId);
            hcr.setPredictionVersion(predictionVersion);
            hcr.setFeatureSource(featureSource);
            hcr.setFeaturesCapturedAt(featuresCapturedAt);
            hcr.setFeaturesCutoffAt(cutoffAt);
            hcr.setFeaturesVerifiedPreEvent(verifiedPreEvent);
            hcr.setEventDate(event.getEventDate());
            hcr.setDayOfWeek(dayOfWeek);
            hcr.setMonthOfYear(monthOfYear);
            hcr.setEventType(event.getEventType());
            hcr.setMealType(event.getMealType());
            hcr.setServingStyle(event.getServingStyle());
            hcr.setFestivalOrHoliday(event.isFestivalOrHoliday());
            hcr.setDishCategory(dish.getCategory());
            hcr.setFoodType(dish.getFoodType());
            hcr.setTasteTags(dish.getTasteTags());
            hcr.setCanonicalUnit(ed.getUnit());
            hcr.setExpectedGuestCount(expectedGuests);
            hcr.setActualGuestCount(event.getActualGuestCount());
            hcr.setGuestCountVariance(metrics.guestCountVariance());
            hcr.setPlannedMenuSnapshot(plannedSnapshot);
            hcr.setActualMenuSnapshot(event.getActualMenuSnapshot());
            hcr.setAddedAfterPrediction(ed.isAddedAfterPrediction());
            hcr.setServingStatus(ed.getServingStatus());
            hcr.setPredictedConsumptionQty(predictedQty);
            hcr.setPreparedQuantity(ed.getPreparedQuantity());
            hcr.setActualConsumedQuantity(ed.getActualConsumedQuantity());
            hcr.setLeftoverQuantity(ed.getLeftoverQuantity());
            hcr.setSignedPredictionError(metrics.signedPredictionError());
            hcr.setAbsoluteError(metrics.absoluteError());
            hcr.setAbsolutePercentageError(metrics.absolutePercentageError());
            hcr.setActualConsumedPerGuest(metrics.actualConsumedPerGuest());
            hcr.setWasteRatio(metrics.wasteRatio());
            hcr.setUnaccountedQuantity(metrics.unaccountedQuantity());
            hcr.setDataQualityFlags(metrics.dataQualityFlags());
            hcr.setMlEligible(mlEligibilityEvaluator.isEligible(event, hcr));

            if (changed || hcr.getId() == null) {
                hcr.setFeedbackRevision(event.getFeedbackRevision());
                hcr.setFeedbackRevisionHistory(event.getFeedbackRevisionHistory());
                hcr.setFeedbackSubmittedAt(event.getFeedbackSubmittedAt());
            }

            hcrRepository.save(hcr);
        }
    }
}
