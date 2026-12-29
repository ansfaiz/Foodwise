package com.foodwise.backend.prediction;

import com.foodwise.backend.ai.GeminiPredictionPayload;
import com.foodwise.backend.ai.GeminiResponseValidator;
import com.foodwise.backend.common.tenant.AuthenticatedTenant;
import com.foodwise.backend.common.tenant.TenantContextService;
import com.foodwise.backend.event.DishServingStatus;
import com.foodwise.backend.event.Event;
import com.foodwise.backend.event.EventDish;
import com.foodwise.backend.event.EventDishRepository;
import com.foodwise.backend.event.EventRepository;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import com.foodwise.backend.prediction.dto.PredictionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Non-transactional orchestrator for prediction generation and retrieval using native Spring AI ChatClient.
 * Keeps AI provider calls outside any database transaction or row lock.
 */
@Service
public class PredictionFacade {

    private static final Logger log = LoggerFactory.getLogger(PredictionFacade.class);

    private final TenantContextService tenantContextService;
    private final PredictionInputAssembler inputAssembler;
    private final ChatClient chatClient;
    private final GeminiResponseValidator responseValidator;
    private final PredictionWriter predictionWriter;
    private final PredictionRetryPolicy retryPolicy;
    private final EventRepository eventRepository;
    private final EventDishRepository eventDishRepository;
    private final PredictionRepository predictionRepository;
    private final PredictionItemRepository predictionItemRepository;
    private final String modelName;
    private final String apiKey;
    private final long timeoutMs;

    public PredictionFacade(
            TenantContextService tenantContextService,
            PredictionInputAssembler inputAssembler,
            ChatClient chatClient,
            GeminiResponseValidator responseValidator,
            PredictionWriter predictionWriter,
            PredictionRetryPolicy retryPolicy,
            EventRepository eventRepository,
            EventDishRepository eventDishRepository,
            PredictionRepository predictionRepository,
            PredictionItemRepository predictionItemRepository,
            @Value("${spring.ai.google.genai.chat.options.model:gemini-3.5-flash-lite}") String modelName,
            @Value("${spring.ai.google.genai.api-key:}") String apiKey,
            @Value("${app.ai.timeout-ms:15000}") long timeoutMs) {
        this.tenantContextService = tenantContextService;
        this.inputAssembler = inputAssembler;
        this.chatClient = chatClient;
        this.responseValidator = responseValidator;
        this.predictionWriter = predictionWriter;
        this.retryPolicy = retryPolicy;
        this.eventRepository = eventRepository;
        this.eventDishRepository = eventDishRepository;
        this.predictionRepository = predictionRepository;
        this.predictionItemRepository = predictionItemRepository;
        this.modelName = modelName;
        this.apiKey = apiKey;
        this.timeoutMs = timeoutMs;
    }

    @Transactional(propagation = Propagation.NEVER)
    public PredictionResponse generatePrediction(Long eventId) {
        AuthenticatedTenant tenant = tenantContextService.requireCurrentTenant();
        PredictionInputAssembler.PredictionInput input =
                inputAssembler.assemble(eventId, tenant.organizationId(), tenant.userId());

        GeminiPredictionPayload payload;
        try {
            String rawJson = invokeChatClient(input.prompt());
            payload = responseValidator.parseAndValidate(rawJson, input.plannedDishes());
        } catch (CoreApiException ex) {
            if (CoreErrorCodes.AI_PROVIDER_FAILED.equals(ex.getCode())
                    || CoreErrorCodes.AI_RESPONSE_INVALID.equals(ex.getCode())) {
                predictionWriter.persistFailure(input, modelName, ex.getMessage());
            }
            throw ex;
        }

        return retryPolicy.executeWithRetry(() ->
                predictionWriter.persistSuccess(input, payload, modelName));
    }

    @Transactional(readOnly = true)
    public PredictionResponse getLatestPrediction(Long eventId) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        Event event = eventRepository.findByIdAndOrganizationId(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Event not found."));

        Prediction prediction = predictionRepository.findTopByEventIdAndOrganizationIdAndLatestTrue(eventId, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "No latest prediction found for this event."));

        List<PredictionItem> items = predictionItemRepository
                .findByPredictionIdAndOrganizationIdOrderByIdAsc(prediction.getId(), orgId);

        List<EventDish> eventDishes = eventDishRepository.findByEventIdAndOrganizationIdOrderByIdAsc(eventId, orgId);
        boolean hasPostPredictionChanges = eventDishes.stream()
                .anyMatch(ed -> ed.getServingStatus() != DishServingStatus.REMOVED && ed.isAddedAfterPrediction());

        boolean stale = !Objects.equals(prediction.getPlannedMenuSnapshot(), event.getPlannedMenuSnapshot())
                || !Objects.equals(prediction.getExpectedGuestCountSnapshot(), event.getExpectedGuestCount())
                || hasPostPredictionChanges;

        return PredictionWriter.toResponse(prediction, items, stale);
    }

    private String invokeChatClient(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_PROVIDER_FAILED,
                    "Gemini API key is not configured.");
        }

        var optionsBuilder = GoogleGenAiChatOptions.builder()
                .model(modelName)
                .temperature(0.2)
                .responseMimeType("application/json");

        long startNs = System.nanoTime();
        try {
            ChatResponse response = CompletableFuture.supplyAsync(() ->
                            chatClient.prompt()
                                    .user(prompt)
                                    .options(optionsBuilder)
                                    .call()
                                    .chatResponse())
                    .get(Math.max(1L, timeoutMs), TimeUnit.MILLISECONDS);

            long latencyMs = (System.nanoTime() - startNs) / 1_000_000L;
            if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
                throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_RESPONSE_INVALID,
                        "AI provider response did not contain prediction content.");
            }

            String text = response.getResult().getOutput().getText();
            if (text == null || text.isBlank()) {
                throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_RESPONSE_INVALID,
                        "AI provider response did not contain prediction content.");
            }

            Usage usage = response.getMetadata() != null ? response.getMetadata().getUsage() : null;
            if (usage != null) {
                log.info("Spring AI Gemini call succeeded: model={}, latencyMs={}, promptTokens={}, completionTokens={}, totalTokens={}",
                        modelName, latencyMs,
                        usage.getPromptTokens(), usage.getCompletionTokens(), usage.getTotalTokens());
            } else {
                log.info("Spring AI Gemini call succeeded: model={}, latencyMs={}", modelName, latencyMs);
            }
            return text;
        } catch (CoreApiException ex) {
            throw ex;
        } catch (TimeoutException ex) {
            log.warn("Spring AI Gemini call timed out: model={}, timeoutMs={}", modelName, timeoutMs);
            throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_PROVIDER_FAILED,
                    "AI provider request timed out.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_PROVIDER_FAILED,
                    "AI provider request interrupted.");
        } catch (ExecutionException ex) {
            log.warn("Spring AI Gemini call failed: model={}, cause={}", modelName,
                    ex.getCause() != null ? ex.getCause().getClass().getSimpleName() : "unknown");
            throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_PROVIDER_FAILED,
                    "AI provider request failed.");
        } catch (Exception ex) {
            log.warn("Spring AI Gemini call failed: model={}, cause={}", modelName, ex.getClass().getSimpleName());
            throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_PROVIDER_FAILED,
                    "AI provider request failed.");
        }
    }
}
