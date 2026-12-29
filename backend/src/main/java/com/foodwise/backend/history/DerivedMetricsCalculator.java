package com.foodwise.backend.history;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Computes derived forecast-error, waste, and data-quality metrics per v1.3.2 Section 14.2.
 */
@Component
public class DerivedMetricsCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal MASS_BALANCE_FLOOR = new BigDecimal("0.050");
    private static final BigDecimal MASS_BALANCE_RATIO = new BigDecimal("0.02");

    public record MetricsResult(
            int guestCountVariance,
            BigDecimal signedPredictionError,
            BigDecimal absoluteError,
            BigDecimal absolutePercentageError,
            BigDecimal actualConsumedPerGuest,
            BigDecimal wasteRatio,
            BigDecimal unaccountedQuantity,
            List<String> dataQualityFlags
    ) {
    }

    public MetricsResult calculate(
            int expectedGuestCount,
            int actualGuestCount,
            BigDecimal predictedQty,
            BigDecimal preparedQty,
            BigDecimal consumedQty,
            BigDecimal leftoverQty) {
        int guestVariance = actualGuestCount - expectedGuestCount;

        BigDecimal signedError = null;
        BigDecimal absError = null;
        BigDecimal ape = null;
        if (predictedQty != null && consumedQty != null) {
            signedError = predictedQty.subtract(consumedQty).setScale(3, RoundingMode.HALF_UP);
            absError = signedError.abs().setScale(3, RoundingMode.HALF_UP);
            if (consumedQty.compareTo(BigDecimal.ZERO) > 0) {
                ape = absError.multiply(HUNDRED).divide(consumedQty, 4, RoundingMode.HALF_UP);
            }
        }

        BigDecimal perGuest = null;
        if (consumedQty != null && actualGuestCount > 0) {
            perGuest = consumedQty.divide(BigDecimal.valueOf(actualGuestCount), 6, RoundingMode.HALF_UP);
        }

        BigDecimal wasteRatio = null;
        if (leftoverQty != null && preparedQty != null && preparedQty.compareTo(BigDecimal.ZERO) > 0) {
            wasteRatio = leftoverQty.divide(preparedQty, 4, RoundingMode.HALF_UP);
        }

        BigDecimal unaccounted = null;
        List<String> flags = new ArrayList<>();
        if (preparedQty != null && consumedQty != null && leftoverQty != null) {
            unaccounted = preparedQty.subtract(consumedQty.add(leftoverQty)).setScale(3, RoundingMode.HALF_UP);
            BigDecimal tolerance = MASS_BALANCE_FLOOR.max(preparedQty.multiply(MASS_BALANCE_RATIO));
            if (unaccounted.abs().compareTo(tolerance) > 0) {
                flags.add("MASS_BALANCE_MISMATCH");
            }
        }

        return new MetricsResult(
                guestVariance,
                signedError,
                absError,
                ape,
                perGuest,
                wasteRatio,
                unaccounted,
                flags
        );
    }
}
