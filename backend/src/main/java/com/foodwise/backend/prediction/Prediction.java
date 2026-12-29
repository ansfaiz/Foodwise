package com.foodwise.backend.prediction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Versioned Gemini prediction run for an Event.
 */
@Entity
@Table(name = "predictions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "requested_by_user_id")
    private Long requestedByUserId;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Builder.Default
    @Column(name = "is_latest", nullable = false)
    private boolean latest = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PredictionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "prediction_basis", nullable = false, length = 32)
    private PredictionBasis predictionBasis;

    @Builder.Default
    @Column(name = "historical_records_used", nullable = false)
    private Integer historicalRecordsUsed = 0;

    @Column(name = "expected_guest_count_snapshot", nullable = false)
    private Integer expectedGuestCountSnapshot;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "planned_menu_snapshot_json", nullable = false)
    private Map<String, Object> plannedMenuSnapshot = new LinkedHashMap<>();

    @Column(name = "model_name", nullable = false, length = 80)
    private String modelName;

    @Builder.Default
    @Column(name = "prompt_version", nullable = false, length = 24)
    private String promptVersion = "v1.3";

    @Enumerated(EnumType.STRING)
    @Column(name = "overall_confidence", length = 16)
    private ConfidenceLevel overallConfidence;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
