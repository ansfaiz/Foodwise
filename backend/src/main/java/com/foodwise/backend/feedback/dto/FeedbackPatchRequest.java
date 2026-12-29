package com.foodwise.backend.feedback.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.dto.OtherCategoryCountsDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

/**
 * Patch DTO for PUT /api/events/{id}/feedback.
 * Tracks field presence explicitly so omitted fields remain unchanged while explicit null clears them.
 */
@Getter
public class FeedbackPatchRequest {

    @NotNull(message = "expectedFeedbackRevision is required")
    @Min(0)
    private Integer expectedFeedbackRevision;

    private Long predictionId;
    private boolean predictionIdPresent;

    @Min(0)
    private Integer actualGuestCount;
    private boolean actualGuestCountPresent;

    @Valid
    private OtherCategoryCountsDto actualOtherCategoryCounts;
    private boolean actualOtherCategoryCountsPresent;

    @Size(max = 1000)
    private String feedbackNotes;
    private boolean feedbackNotesPresent;

    @Valid
    private List<DishOutcomePatch> dishOutcomes;
    private boolean dishOutcomesPresent;

    @JsonSetter("expectedFeedbackRevision")
    public void setExpectedFeedbackRevision(Integer expectedFeedbackRevision) {
        this.expectedFeedbackRevision = expectedFeedbackRevision;
    }

    @JsonSetter("predictionId")
    public void setPredictionId(Long predictionId) {
        this.predictionId = predictionId;
        this.predictionIdPresent = true;
    }

    @JsonSetter("actualGuestCount")
    public void setActualGuestCount(Integer actualGuestCount) {
        this.actualGuestCount = actualGuestCount;
        this.actualGuestCountPresent = true;
    }

    @JsonSetter("actualOtherCategoryCounts")
    public void setActualOtherCategoryCounts(OtherCategoryCountsDto actualOtherCategoryCounts) {
        this.actualOtherCategoryCounts = actualOtherCategoryCounts;
        this.actualOtherCategoryCountsPresent = true;
    }

    @JsonSetter("feedbackNotes")
    public void setFeedbackNotes(String feedbackNotes) {
        this.feedbackNotes = feedbackNotes;
        this.feedbackNotesPresent = true;
    }

    @JsonSetter("dishOutcomes")
    public void setDishOutcomes(List<DishOutcomePatch> dishOutcomes) {
        this.dishOutcomes = dishOutcomes;
        this.dishOutcomesPresent = true;
    }

    @Getter
    public static class DishOutcomePatch {
        @NotNull(message = "eventDishId is required")
        private Long eventDishId;

        private DishServingStatus servingStatus;
        private boolean servingStatusPresent;

        private String unit;
        private boolean unitPresent;

        @DecimalMin("0.000")
        private BigDecimal preparedQuantity;
        private boolean preparedQuantityPresent;

        @DecimalMin("0.000")
        private BigDecimal actualConsumedQuantity;
        private boolean actualConsumedQuantityPresent;

        @DecimalMin("0.000")
        private BigDecimal leftoverQuantity;
        private boolean leftoverQuantityPresent;

        @Size(max = 500)
        private String outcomeNotes;
        private boolean outcomeNotesPresent;

        @JsonSetter("eventDishId")
        public void setEventDishId(Long eventDishId) {
            this.eventDishId = eventDishId;
        }

        @JsonSetter("servingStatus")
        public void setServingStatus(DishServingStatus servingStatus) {
            this.servingStatus = servingStatus;
            this.servingStatusPresent = true;
        }

        @JsonSetter("unit")
        public void setUnit(String unit) {
            this.unit = unit;
            this.unitPresent = true;
        }

        @JsonSetter("preparedQuantity")
        public void setPreparedQuantity(BigDecimal preparedQuantity) {
            this.preparedQuantity = preparedQuantity;
            this.preparedQuantityPresent = true;
        }

        @JsonSetter("actualConsumedQuantity")
        public void setActualConsumedQuantity(BigDecimal actualConsumedQuantity) {
            this.actualConsumedQuantity = actualConsumedQuantity;
            this.actualConsumedQuantityPresent = true;
        }

        @JsonSetter("leftoverQuantity")
        public void setLeftoverQuantity(BigDecimal leftoverQuantity) {
            this.leftoverQuantity = leftoverQuantity;
            this.leftoverQuantityPresent = true;
        }

        @JsonSetter("outcomeNotes")
        public void setOutcomeNotes(String outcomeNotes) {
            this.outcomeNotes = outcomeNotes;
            this.outcomeNotesPresent = true;
        }
    }
}
