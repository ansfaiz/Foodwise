package com.foodwise.backend.history;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class DerivedMetricsCalculatorTest {

    private final DerivedMetricsCalculator calculator = new DerivedMetricsCalculator();

    @Test
    void computesMetricsAndMassBalanceMismatchWarning() {
        var result = calculator.calculate(
                200,
                185,
                new BigDecimal("45.000"),
                new BigDecimal("52.000"),
                new BigDecimal("43.000"),
                new BigDecimal("7.500")
        );

        assertThat(result.guestCountVariance()).isEqualTo(-15);
        assertThat(result.signedPredictionError()).isEqualByComparingTo("2.000");
        assertThat(result.absoluteError()).isEqualByComparingTo("2.000");
        assertThat(result.absolutePercentageError()).isEqualByComparingTo("4.6512");
        assertThat(result.actualConsumedPerGuest()).isEqualByComparingTo("0.232432");
        assertThat(result.wasteRatio()).isEqualByComparingTo("0.1442");
        assertThat(result.unaccountedQuantity()).isEqualByComparingTo("1.500");
        assertThat(result.dataQualityFlags()).containsExactly("MASS_BALANCE_MISMATCH");
    }

    @Test
    void handlesZeroConsumptionAndZeroGuestsSafely() {
        var result = calculator.calculate(
                100,
                0,
                new BigDecimal("10.000"),
                new BigDecimal("0.000"),
                new BigDecimal("0.000"),
                new BigDecimal("0.000")
        );

        assertThat(result.guestCountVariance()).isEqualTo(-100);
        assertThat(result.absolutePercentageError()).isNull();
        assertThat(result.actualConsumedPerGuest()).isNull();
        assertThat(result.wasteRatio()).isNull();
        assertThat(result.dataQualityFlags()).isEmpty();
    }
}
