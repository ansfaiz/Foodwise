package com.foodwise.backend.common.db;

import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Classifies PostgreSQL and TiDB PostgreSQL-compatible errors safely.
 * Checks structured ServerErrorMessage.getConstraint() first, then falls back
 * to matching known quoted constraint names in SQLException.getMessage().
 */
@Component
public class PgErrorClassifier {

    private static final List<String> KNOWN_CONSTRAINTS = List.of(
            "uq_predictions_event_version",
            "uq_predictions_one_latest",
            "trg_events_lineage_lock",
            "uq_dishes_org_norm_name",
            "uq_event_dishes_event_dish",
            "fk_ed_dish_org_unit",
            "fk_ed_event_org",
            "fk_predictions_event_org",
            "fk_events_feedback_prediction",
            "fk_hcr_locked_prediction",
            "uq_hcr_event_dish",
            "uq_pred_items_pred_dish"
    );

    public record PgErrorInfo(String sqlState, String constraintName) {
    }

    public Optional<PgErrorInfo> extractPgError(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof PSQLException pg) {
                String sqlState = pg.getSQLState();
                String constraint = resolveConstraintName(pg);
                return Optional.of(new PgErrorInfo(sqlState, constraint));
            }
        }
        return Optional.empty();
    }

    public boolean isPredictionVersionConflict(Throwable error) {
        return extractPgError(error)
                .map(info -> "23505".equals(info.sqlState())
                        && "uq_predictions_event_version".equals(info.constraintName()))
                .orElse(false);
    }

    public boolean isLockOrSerializationFailure(Throwable error) {
        return extractPgError(error)
                .map(info -> "55P03".equals(info.sqlState())
                        || "40P01".equals(info.sqlState())
                        || "40001".equals(info.sqlState()))
                .orElse(false);
    }

    private String resolveConstraintName(PSQLException pg) {
        ServerErrorMessage server = pg.getServerErrorMessage();
        if (server != null && server.getConstraint() != null && !server.getConstraint().isBlank()) {
            return server.getConstraint();
        }
        String msg = pg.getMessage();
        if (msg == null) {
            return null;
        }
        for (String known : KNOWN_CONSTRAINTS) {
            if (msg.contains("\"" + known + "\"") || msg.contains(known)) {
                return known;
            }
        }
        return null;
    }
}
