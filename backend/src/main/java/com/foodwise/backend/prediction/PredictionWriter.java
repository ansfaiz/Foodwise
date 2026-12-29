package com.foodwise.backend.prediction;

import com.foodwise.backend.ai.GeminiPredictionPayload;
import com.foodwise.backend.common.db.TransactionLockHelper;
import com.foodwise.backend.event.Event;
import com.foodwise.backend.event.EventRepository;
import com.foodwise.backend.event.EventStatus;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import com.foodwise.backend.prediction.dto.PredictionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class PredictionWriter {

    private final EventRepository eventRepository;
    private final PredictionRepository predictionRepository;
    private final PredictionItemRepository predictionItemRepository;
    private final TransactionLockHelper transactionLockHelper;
    private final Clock clock;

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public PredictionResponse persistSuccess(
            PredictionInputAssembler.PredictionInput input,
            GeminiPredictionPayload payload,
            String modelName) {
        transactionLockHelper.setLockTimeout();
        Event event = eventRepository.lockByIdAndOrg(input.eventId(), input.organizationId())
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));

        if (event.getFeedbackRevision() > 0 || event.getStatus() == EventStatus.COMPLETED
                || event.getStatus() == EventStatus.CANCELLED) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.INVALID_EVENT_STATE,
                    "Predictions cannot be persisted after feedback has started or event is completed/cancelled.");
        }

        if (!Objects.equals(input.plannedSnapshotCapturedAt(), event.getPlannedSnapshotCapturedAt())
                || !Objects.equals(input.expectedGuestCountSnapshot(), event.getExpectedGuestCount())) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.INPUT_CHANGED,
                    "Event details or menu changed while generating prediction; please retry.");
        }

        Instant now = clock.instant();
        predictionRepository.retireLatest(input.organizationId(), input.eventId(), now);
        int nextVersion = predictionRepository.findMaxVersionByEventId(input.eventId(), input.organizationId()) + 1;

        Prediction prediction = predictionRepository.save(Prediction.builder()
                .organizationId(input.organizationId())
                .eventId(input.eventId())
                .requestedByUserId(input.userId())
                .version(nextVersion)
                .latest(true)
                .status(PredictionStatus.SUCCESS)
                .predictionBasis(input.historyResult().predictionBasis())
                .historicalRecordsUsed(input.historyResult().totalRecordsUsed())
                .expectedGuestCountSnapshot(input.expectedGuestCountSnapshot())
                .plannedMenuSnapshot(input.plannedMenuSnapshot())
                .modelName(modelName)
                .promptVersion("v1.3")
                .overallConfidence(payload.overallConfidence())
                .generatedAt(now)
                .build());

        List<PredictionItem> items = payload.items().stream()
                .map(i -> predictionItemRepository.save(PredictionItem.builder()
                        .organizationId(input.organizationId())
                        .eventId(input.eventId())
                        .predictionId(prediction.getId())
                        .eventDishId(i.eventDishId())
                        .dishId(i.dishId())
                        .estimatedConsumption(i.estimatedConsumption())
                        .unit(i.unit())
                        .confidence(i.confidence())
                        .reasoning(i.reasoning())
                        .assumptions(i.assumptions())
                        .build()))
                .toList();

        if (event.getStatus() == EventStatus.PLANNED) {
            event.setStatus(EventStatus.PREDICTED);
            eventRepository.save(event);
        }

        return toResponse(prediction, items, false);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public void persistFailure(
            PredictionInputAssembler.PredictionInput input,
            String modelName,
            String failureReason) {
        transactionLockHelper.setLockTimeout();
        Event event = eventRepository.lockByIdAndOrg(input.eventId(), input.organizationId()).orElse(null);
        if (event == null || event.getFeedbackRevision() > 0) {
            return;
        }
        int nextVersion = predictionRepository.findMaxVersionByEventId(input.eventId(), input.organizationId()) + 1;
        String safeReason = (failureReason != null && failureReason.length() > 500)
                ? failureReason.substring(0, 500)
                : (failureReason != null ? failureReason : "AI provider failed");

        predictionRepository.save(Prediction.builder()
                .organizationId(input.organizationId())
                .eventId(input.eventId())
                .requestedByUserId(input.userId())
                .version(nextVersion)
                .latest(false)
                .status(PredictionStatus.FAILED)
                .predictionBasis(input.historyResult().predictionBasis())
                .historicalRecordsUsed(input.historyResult().totalRecordsUsed())
                .expectedGuestCountSnapshot(input.expectedGuestCountSnapshot())
                .plannedMenuSnapshot(input.plannedMenuSnapshot())
                .modelName(modelName)
                .promptVersion("v1.3")
                .failureReason(safeReason)
                .generatedAt(clock.instant())
                .build());
    }

    public static PredictionResponse toResponse(Prediction p, List<PredictionItem> items, boolean stale) {
        List<PredictionResponse.ItemDto> itemDtos = items.stream()
                .map(i -> new PredictionResponse.ItemDto(
                        i.getId(),
                        i.getEventDishId(),
                        i.getDishId(),
                        i.getEstimatedConsumption(),
                        i.getUnit(),
                        i.getConfidence(),
                        i.getReasoning(),
                        i.getAssumptions()
                ))
                .toList();
        return new PredictionResponse(
                p.getId(),
                p.getEventId(),
                p.getVersion(),
                p.isLatest(),
                p.getStatus(),
                stale,
                p.getPredictionBasis(),
                p.getHistoricalRecordsUsed(),
                p.getExpectedGuestCountSnapshot(),
                p.getOverallConfidence(),
                p.getModelName(),
                p.getPromptVersion(),
                p.getGeneratedAt(),
                itemDtos
        );
    }
}
