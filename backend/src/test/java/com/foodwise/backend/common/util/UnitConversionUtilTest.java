package com.foodwise.backend.common.util;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnitConversionUtilTest {

    private final UnitConversionUtil util = new UnitConversionUtil();

    @Test
    void convertsGramsAndMillilitersToCanonical() {
        assertThat(util.toCanonical(new BigDecimal("250"), "g", CanonicalUnit.KG))
                .isEqualByComparingTo("0.250");
        assertThat(util.toCanonical(new BigDecimal("1500"), "ML", CanonicalUnit.L))
                .isEqualByComparingTo("1.500");
        assertThat(util.toCanonical(new BigDecimal("12"), "pcs", CanonicalUnit.PIECE))
                .isEqualByComparingTo("12.000");
    }

    @Test
    void rejectsIncompatibleUnitsAndNegativeValues() {
        assertThatThrownBy(() -> util.toCanonical(new BigDecimal("10"), "L", CanonicalUnit.KG))
                .isInstanceOf(CoreApiException.class)
                .extracting("code").isEqualTo(CoreErrorCodes.UNIT_MISMATCH);

        assertThatThrownBy(() -> util.toCanonical(new BigDecimal("-1"), "KG", CanonicalUnit.KG))
                .isInstanceOf(CoreApiException.class)
                .extracting("code").isEqualTo(CoreErrorCodes.VALIDATION_FAILED);
    }
}
