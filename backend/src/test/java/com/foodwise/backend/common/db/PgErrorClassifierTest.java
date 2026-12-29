package com.foodwise.backend.common.db;

import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.postgresql.util.ServerErrorMessage;

import static org.assertj.core.api.Assertions.assertThat;

class PgErrorClassifierTest {

    private final PgErrorClassifier classifier = new PgErrorClassifier();

    @Test
    void extractsStructuredConstraintWhenPresent() {
        ServerErrorMessage serverMsg = new ServerErrorMessage("duplicate key") {
            @Override
            public String getSQLState() {
                return "23505";
            }

            @Override
            public String getConstraint() {
                return "uq_predictions_event_version";
            }
        };
        PSQLException pgEx = new PSQLException(serverMsg);
        RuntimeException wrapped = new RuntimeException("outer", pgEx);

        assertThat(classifier.isPredictionVersionConflict(wrapped)).isTrue();
        assertThat(classifier.extractPgError(wrapped))
                .contains(new PgErrorClassifier.PgErrorInfo("23505", "uq_predictions_event_version"));
    }

    @Test
    void fallsBackToQuotedMessageParsingWhenServerConstraintIsNull() {
        PSQLException pgEx = new PSQLException(
                "ERROR: duplicate key value violates unique constraint \"uq_predictions_event_version\"",
                PSQLState.UNIQUE_VIOLATION) {
            @Override
            public String getSQLState() {
                return "23505";
            }
        };

        assertThat(classifier.isPredictionVersionConflict(pgEx)).isTrue();
    }

    @Test
    void detectsTriggerLineageLockFromMessageFallback() {
        PSQLException pgEx = new PSQLException(
                "ERROR: trg_events_lineage_lock: feedback lineage is locked for event 42",
                PSQLState.CHECK_VIOLATION) {
            @Override
            public String getSQLState() {
                return "23514";
            }
        };

        var info = classifier.extractPgError(pgEx);
        assertThat(info).contains(new PgErrorClassifier.PgErrorInfo("23514", "trg_events_lineage_lock"));
    }

    @Test
    void detectsLockTimeoutAndDeadlockAsContention() {
        PSQLException lockTimeout = new PSQLException("canceling statement due to lock timeout", PSQLState.UNKNOWN_STATE) {
            @Override
            public String getSQLState() {
                return "55P03";
            }
        };
        PSQLException other = new PSQLException("some other error", PSQLState.UNKNOWN_STATE);

        assertThat(classifier.isLockOrSerializationFailure(lockTimeout)).isTrue();
        assertThat(classifier.isLockOrSerializationFailure(other)).isFalse();
    }
}
