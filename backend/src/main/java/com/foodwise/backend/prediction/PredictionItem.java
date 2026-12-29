package com.foodwise.backend.prediction;

import com.foodwise.backend.dish.CanonicalUnit;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Dish-level predicted consumption item within a Prediction.
 */
@Entity
@Table(name = "prediction_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PredictionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "prediction_id", nullable = false)
    private Long predictionId;

    @Column(name = "event_dish_id", nullable = false)
    private Long eventDishId;

    @Column(name = "dish_id", nullable = false)
    private Long dishId;

    @Column(name = "estimated_consumption", nullable = false, precision = 12, scale = 3)
    private BigDecimal estimatedConsumption;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit", nullable = false, length = 16)
    private CanonicalUnit unit;

    @Enumerated(EnumType.STRING)
    @Column(name = "confidence", nullable = false, length = 16)
    private ConfidenceLevel confidence;

    @Column(name = "reasoning", length = 1000)
    private String reasoning;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "assumptions_json", nullable = false)
    private List<String> assumptions = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
