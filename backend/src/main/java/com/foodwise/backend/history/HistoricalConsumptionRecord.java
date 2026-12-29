package com.foodwise.backend.history;

import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.dish.DishCategory;
import com.foodwise.backend.dish.FoodType;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.EventType;
import com.foodwise.backend.event.MealType;
import com.foodwise.backend.event.ServingStyle;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Row-wise ML-ready historical consumption record for one event-dish pair.
 */
@Entity
@Table(name = "historical_consumption_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HistoricalConsumptionRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "dish_id", nullable = false)
    private Long dishId;

    @Column(name = "event_dish_id", nullable = false)
    private Long eventDishId;

    @Column(name = "prediction_id")
    private Long predictionId;

    @Column(name = "prediction_item_id")
    private Long predictionItemId;

    @Column(name = "prediction_version")
    private Integer predictionVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "feature_source", nullable = false, length = 24)
    private FeatureSource featureSource;

    @Column(name = "features_captured_at", nullable = false)
    private Instant featuresCapturedAt;

    @Column(name = "features_cutoff_at", nullable = false)
    private Instant featuresCutoffAt;

    @Builder.Default
    @Column(name = "features_verified_pre_event", nullable = false)
    private boolean featuresVerifiedPreEvent = false;

    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    @Column(name = "day_of_week", nullable = false)
    private Short dayOfWeek;

    @Column(name = "month_of_year", nullable = false)
    private Short monthOfYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private EventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false, length = 24)
    private MealType mealType;

    @Enumerated(EnumType.STRING)
    @Column(name = "serving_style", nullable = false, length = 24)
    private ServingStyle servingStyle;

    @Builder.Default
    @Column(name = "is_festival_or_holiday", nullable = false)
    private boolean festivalOrHoliday = false;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "dish_category", nullable = false, length = 24)
    private DishCategory dishCategory = DishCategory.MAIN_COURSE;

    @Enumerated(EnumType.STRING)
    @Column(name = "food_type", nullable = false, length = 16)
    private FoodType foodType;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "taste_tags_json", nullable = false)
    private List<String> tasteTags = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "canonical_unit", nullable = false, length = 16)
    private CanonicalUnit canonicalUnit;

    @Column(name = "expected_guest_count", nullable = false)
    private Integer expectedGuestCount;

    @Column(name = "actual_guest_count", nullable = false)
    private Integer actualGuestCount;

    @Column(name = "guest_count_variance", nullable = false)
    private Integer guestCountVariance;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "planned_menu_snapshot_json", nullable = false)
    private Map<String, Object> plannedMenuSnapshot = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "actual_menu_snapshot_json")
    private Map<String, Object> actualMenuSnapshot;

    @Builder.Default
    @Column(name = "added_after_prediction", nullable = false)
    private boolean addedAfterPrediction = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "serving_status", nullable = false, length = 20)
    private DishServingStatus servingStatus;

    @Column(name = "predicted_consumption_qty", precision = 12, scale = 3)
    private BigDecimal predictedConsumptionQty;

    @Column(name = "prepared_quantity", precision = 12, scale = 3)
    private BigDecimal preparedQuantity;

    @Column(name = "actual_consumed_quantity", precision = 12, scale = 3)
    private BigDecimal actualConsumedQuantity;

    @Column(name = "leftover_quantity", precision = 12, scale = 3)
    private BigDecimal leftoverQuantity;

    @Column(name = "signed_prediction_error", precision = 12, scale = 3)
    private BigDecimal signedPredictionError;

    @Column(name = "absolute_error", precision = 12, scale = 3)
    private BigDecimal absoluteError;

    @Column(name = "absolute_percentage_error", precision = 20, scale = 4)
    private BigDecimal absolutePercentageError;

    @Column(name = "actual_consumed_per_guest", precision = 12, scale = 6)
    private BigDecimal actualConsumedPerGuest;

    @Column(name = "waste_ratio", precision = 20, scale = 4)
    private BigDecimal wasteRatio;

    @Column(name = "unaccounted_quantity", precision = 12, scale = 3)
    private BigDecimal unaccountedQuantity;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "data_quality_flags_json", nullable = false)
    private List<String> dataQualityFlags = new ArrayList<>();

    @Builder.Default
    @Column(name = "is_ml_eligible", nullable = false)
    private boolean mlEligible = false;

    @Builder.Default
    @Column(name = "feedback_revision", nullable = false)
    private Integer feedbackRevision = 1;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "feedback_revision_history_json", nullable = false)
    private List<Map<String, Object>> feedbackRevisionHistory = new ArrayList<>();

    @Column(name = "feedback_submitted_at", nullable = false)
    private Instant feedbackSubmittedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
