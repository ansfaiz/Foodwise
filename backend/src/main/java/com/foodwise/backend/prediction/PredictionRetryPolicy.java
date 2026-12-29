package com.foodwise.backend.prediction;

import com.foodwise.backend.common.db.PgErrorClassifier;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Retries prediction persistence ONLY on SQLSTATE 23505 for uq_predictions_event_version (up to 3 attempts).
 */
@Component
@RequiredArgsConstructor
public class PredictionRetryPolicy {

    private static final int MAX_ATTEMPTS = 3;

    private final PgErrorClassifier pgErrorClassifier;

    public <T> T executeWithRetry(Supplier<T> action) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return action.get();
            } catch (RuntimeException ex) {
                if (pgErrorClassifier.isPredictionVersionConflict(ex)) {
                    if (attempt == MAX_ATTEMPTS) {
                        throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.PREDICTION_CONTENTION,
                                "Prediction version conflict after retries; please retry.");
                    }
                    sleepJittered(attempt);
                    continue;
                }
                if (pgErrorClassifier.isLockOrSerializationFailure(ex)) {
                    throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.PREDICTION_CONTENTION,
                            "Prediction write contention; please retry.");
                }
                throw ex;
            }
        }
        throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.PREDICTION_CONTENTION,
                "Prediction contention; please retry.");
    }

    private void sleepJittered(int attempt) {
        long baseMs = 25L * attempt;
        long jitter = ThreadLocalRandom.current().nextLong(10L, 40L);
        try {
            Thread.sleep(baseMs + jitter);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}
