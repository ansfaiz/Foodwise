package com.foodwise.backend.prediction;

import com.foodwise.backend.common.db.PgErrorClassifier;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PredictionRetryPolicyTest {

    private final PredictionRetryPolicy policy = new PredictionRetryPolicy(new PgErrorClassifier());

    @Test
    void retriesOnlyOnPredictionVersionConflictAndSucceedsWithinThreeAttempts() {
        AtomicInteger attempts = new AtomicInteger(0);
        String result = policy.executeWithRetry(() -> {
            if (attempts.incrementAndGet() < 3) {
                throw new RuntimeException("wrap", new PSQLException(
                        "duplicate key value violates unique constraint \"uq_predictions_event_version\"",
                        PSQLState.UNIQUE_VIOLATION) {
                    @Override
                    public String getSQLState() {
                        return "23505";
                    }
                });
            }
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(attempts.get()).isEqualTo(3);
    }

    @Test
    void doesNotRetryOnOneLatestConflict() {
        AtomicInteger attempts = new AtomicInteger(0);
        RuntimeException oneLatestEx = new RuntimeException("wrap", new PSQLException(
                "duplicate key value violates unique constraint \"uq_predictions_one_latest\"",
                PSQLState.UNIQUE_VIOLATION) {
            @Override
            public String getSQLState() {
                return "23505";
            }
        });

        assertThatThrownBy(() -> policy.executeWithRetry(() -> {
            attempts.incrementAndGet();
            throw oneLatestEx;
        })).isSameAs(oneLatestEx);
        assertThat(attempts.get()).isEqualTo(1);
    }

    @Test
    void throwsContentionAfterThreeVersionConflicts() {
        RuntimeException versionEx = new RuntimeException("wrap", new PSQLException(
                "duplicate key value violates unique constraint \"uq_predictions_event_version\"",
                PSQLState.UNIQUE_VIOLATION) {
            @Override
            public String getSQLState() {
                return "23505";
            }
        });

        assertThatThrownBy(() -> policy.executeWithRetry(() -> {
            throw versionEx;
        }))
                .isInstanceOf(CoreApiException.class)
                .extracting("code").isEqualTo(CoreErrorCodes.PREDICTION_CONTENTION);
    }
}
