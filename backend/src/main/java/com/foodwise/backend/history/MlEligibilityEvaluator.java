package com.foodwise.backend.history;

import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.Event;
import com.foodwise.backend.event.EventStatus;
import org.springframework.stereotype.Component;

/**
 * Evaluates ML training eligibility per v1.3.2 Section 11.
 */
@Component
public class MlEligibilityEvaluator {

    public boolean isEligible(Event event, HistoricalConsumptionRecord hcr) {
        if (event.getStatus() != EventStatus.COMPLETED) {
            return false;
        }
        if (hcr.getActualGuestCount() == null || hcr.getActualGuestCount() <= 0) {
            return false;
        }
        if (hcr.getServingStatus() != DishServingStatus.SERVED || hcr.isAddedAfterPrediction()) {
            return false;
        }
        if (hcr.getActualConsumedQuantity() == null) {
            return false;
        }
        if (hcr.getPlannedMenuSnapshot() == null || hcr.getActualMenuSnapshot() == null) {
            return false;
        }
        return hcr.isFeaturesVerifiedPreEvent();
    }
}
