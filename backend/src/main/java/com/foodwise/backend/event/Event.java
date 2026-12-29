package com.foodwise.backend.event;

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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Organization-scoped meal/catering event with planned/actual snapshots and feedback lineage lock.
 */
@Entity
@Table(name = "events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "feedback_prediction_id")
    private Long feedbackPredictionId;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private EventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false, length = 24)
    private MealType mealType;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "serving_style", nullable = false, length = 24)
    private ServingStyle servingStyle = ServingStyle.BUFFET;

    @Builder.Default
    @Column(name = "is_festival_or_holiday", nullable = false)
    private boolean festivalOrHoliday = false;

    @Column(name = "expected_guest_count", nullable = false)
    private Integer expectedGuestCount;

    @Column(name = "actual_guest_count")
    private Integer actualGuestCount;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EventStatus status = EventStatus.PLANNED;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "planned_menu_snapshot_json", nullable = false)
    private Map<String, Object> plannedMenuSnapshot = new LinkedHashMap<>();

    @Column(name = "planned_snapshot_captured_at", nullable = false)
    private Instant plannedSnapshotCapturedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "actual_menu_snapshot_json")
    private Map<String, Object> actualMenuSnapshot;

    @Builder.Default
    @Column(name = "feedback_revision", nullable = false)
    private Integer feedbackRevision = 0;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "feedback_revision_history_json", nullable = false)
    private List<Map<String, Object>> feedbackRevisionHistory = new ArrayList<>();

    @Column(name = "feedback_submitted_at")
    private Instant feedbackSubmittedAt;

    @Column(name = "feedback_notes", length = 1000)
    private String feedbackNotes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
