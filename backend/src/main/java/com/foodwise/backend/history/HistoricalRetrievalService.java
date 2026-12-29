package com.foodwise.backend.history;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.Event;
import com.foodwise.backend.event.EventDish;
import com.foodwise.backend.prediction.PredictionBasis;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SQL-first, organization-scoped historical retrieval for Gemini prediction context.
 * Independent of ML eligibility; excludes target event, future events, and unserved/removed dishes.
 */
@Service
@RequiredArgsConstructor
public class HistoricalRetrievalService {

    private final HistoricalConsumptionRecordRepository hcrRepository;

    @Value("${app.history.top-k:7}")
    private int topK;

    public record DishHistorySummary(
            Long dishId,
            CanonicalUnit unit,
            int recordCount,
            BigDecimal avgConsumedPerGuest,
            BigDecimal medianConsumedPerGuest,
            List<HistoricalConsumptionRecord> records
    ) {
    }

    public record RetrievalResult(
            PredictionBasis predictionBasis,
            int totalRecordsUsed,
            Map<Long, DishHistorySummary> byDishId
    ) {
    }

    @Transactional(readOnly = true)
    public RetrievalResult retrieveForEvent(Event event, List<EventDish> plannedDishes) {
        Map<Long, DishHistorySummary> byDishId = new LinkedHashMap<>();
        int dishesWithHistory = 0;
        int totalRecordsUsed = 0;

        for (EventDish ed : plannedDishes) {
            List<HistoricalConsumptionRecord> records = hcrRepository.findDishHistoryForPrediction(
                    event.getOrganizationId(),
                    ed.getDishId(),
                    event.getEventDate(),
                    event.getId(),
                    DishServingStatus.SERVED,
                    PageRequest.of(0, Math.max(1, topK))
            );
            if (!records.isEmpty()) {
                dishesWithHistory++;
                totalRecordsUsed += records.size();
            }

            List<BigDecimal> perGuestValues = records.stream()
                    .map(r -> computePerGuest(r))
                    .filter(v -> v != null)
                    .sorted()
                    .toList();

            BigDecimal avg = computeAverage(perGuestValues);
            BigDecimal median = computeMedian(perGuestValues);

            byDishId.put(ed.getDishId(), new DishHistorySummary(
                    ed.getDishId(),
                    ed.getUnit(),
                    records.size(),
                    avg,
                    median,
                    records
            ));
        }

        PredictionBasis basis;
        if (dishesWithHistory == 0) {
            basis = PredictionBasis.COLD_START;
        } else if (dishesWithHistory < plannedDishes.size()) {
            basis = PredictionBasis.PARTIAL_HISTORY;
        } else {
            basis = PredictionBasis.HISTORY_BASED;
        }

        return new RetrievalResult(basis, totalRecordsUsed, byDishId);
    }

    private BigDecimal computePerGuest(HistoricalConsumptionRecord r) {
        if (r.getActualConsumedPerGuest() != null) {
            return r.getActualConsumedPerGuest();
        }
        if (r.getActualConsumedQuantity() != null && r.getActualGuestCount() != null && r.getActualGuestCount() > 0) {
            return r.getActualConsumedQuantity().divide(
                    BigDecimal.valueOf(r.getActualGuestCount()), 6, RoundingMode.HALF_UP);
        }
        return null;
    }

    private BigDecimal computeAverage(List<BigDecimal> values) {
        if (values.isEmpty()) {
            return null;
        }
        BigDecimal sum = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(values.size()), 6, RoundingMode.HALF_UP);
    }

    private BigDecimal computeMedian(List<BigDecimal> sorted) {
        if (sorted.isEmpty()) {
            return null;
        }
        int n = sorted.size();
        if (n % 2 == 1) {
            return sorted.get(n / 2);
        }
        return sorted.get(n / 2 - 1).add(sorted.get(n / 2))
                .divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
    }
}
