package com.foodwise.backend.common.util;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Converts input quantities into a dish's canonical unit (KG, L, PIECE).
 */
@Component
public class UnitConversionUtil {

    private static final BigDecimal THOUSAND = new BigDecimal("1000");

    public BigDecimal toCanonical(BigDecimal quantity, String inputUnit, CanonicalUnit targetUnit) {
        if (quantity == null) {
            return null;
        }
        if (quantity.compareTo(BigDecimal.ZERO) < 0) {
            throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                    "Quantity must be non-negative.");
        }
        if (inputUnit == null || inputUnit.isBlank()) {
            return quantity.setScale(3, RoundingMode.HALF_UP);
        }
        String normalized = inputUnit.trim().toUpperCase(Locale.ROOT);
        return switch (targetUnit) {
            case KG -> switch (normalized) {
                case "KG" -> quantity.setScale(3, RoundingMode.HALF_UP);
                case "G", "GRAM", "GRAMS" -> quantity.divide(THOUSAND, 3, RoundingMode.HALF_UP);
                default -> throw mismatch(inputUnit, targetUnit);
            };
            case L -> switch (normalized) {
                case "L", "LITER", "LITRE", "LITERS", "LITRES" -> quantity.setScale(3, RoundingMode.HALF_UP);
                case "ML" -> quantity.divide(THOUSAND, 3, RoundingMode.HALF_UP);
                default -> throw mismatch(inputUnit, targetUnit);
            };
            case PIECE -> switch (normalized) {
                case "PIECE", "PIECES", "PCS", "PC" -> quantity.setScale(3, RoundingMode.HALF_UP);
                default -> throw mismatch(inputUnit, targetUnit);
            };
        };
    }

    private CoreApiException mismatch(String inputUnit, CanonicalUnit targetUnit) {
        return new CoreApiException(
                HttpStatus.BAD_REQUEST,
                CoreErrorCodes.UNIT_MISMATCH,
                "Unit '" + inputUnit + "' cannot be converted to canonical unit " + targetUnit);
    }
}
