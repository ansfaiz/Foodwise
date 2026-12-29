package com.foodwise.backend.event;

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
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Individual Main Course line item belonging to an Event.
 */
@Entity
@Table(name = "event_dishes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventDish {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "dish_id", nullable = false)
    private Long dishId;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit", nullable = false, length = 16)
    private CanonicalUnit unit;

    @Column(name = "planned_portion_qty", precision = 12, scale = 3)
    private BigDecimal plannedPortionQty;

    @Column(name = "notes", length = 500)
    private String notes;

    @Builder.Default
    @Column(name = "unplanned", nullable = false)
    private boolean unplanned = false;

    @Builder.Default
    @Column(name = "added_after_prediction", nullable = false)
    private boolean addedAfterPrediction = false;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "serving_status", nullable = false, length = 20)
    private DishServingStatus servingStatus = DishServingStatus.PLANNED;

    @Column(name = "prepared_quantity", precision = 12, scale = 3)
    private BigDecimal preparedQuantity;

    @Column(name = "actual_consumed_quantity", precision = 12, scale = 3)
    private BigDecimal actualConsumedQuantity;

    @Column(name = "leftover_quantity", precision = 12, scale = 3)
    private BigDecimal leftoverQuantity;

    @Column(name = "outcome_notes", length = 500)
    private String outcomeNotes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
