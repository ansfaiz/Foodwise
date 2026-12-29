package com.foodwise.backend;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import com.foodwise.backend.prediction.Prediction;
import com.foodwise.backend.prediction.PredictionRepository;
import com.foodwise.backend.prediction.PredictionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PredictionIntegrationTest {

    private static final AtomicReference<Function<String, String>> GEMINI_HANDLER = new AtomicReference<>();

    @TestConfiguration
    static class StubChatClientConfig {
        @Bean
        @Primary
        ChatClient stubChatClient() {
            ChatModel stubModel = (Prompt prompt) -> {
                String content = GEMINI_HANDLER.get().apply(prompt.getContents());
                return new ChatResponse(List.of(new Generation(new AssistantMessage(content))));
            };
            return ChatClient.create(stubModel);
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PredictionRepository predictionRepository;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        String email = "pred-" + UUID.randomUUID() + "@foodwise.test";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Pred Chef",
                                  "email": "%s",
                                  "password": "Password123!",
                                  "organization": {
                                    "organizationName": "Pred Kitchen",
                                    "organizationType": "CATERING",
                                    "addressLine": "42 AI Lane",
                                    "city": "Pune",
                                    "country": "IN"
                                  }
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    @Test
    void generatesColdStartPredictionHandlesFailureAndSoftDeletesReferencedDish() throws Exception {
        long dish1 = createDish("Paneer Tikka Masala");
        long dish2 = createDish("Jeera Rice");
        long eventId = createEvent();

        MvcResult addRes = mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dishes\":[{\"dishId\":" + dish1 + ",\"plannedPortionQty\":0.200}]}"))
                .andExpect(status().isCreated())
                .andReturn();
        long eventDish1 = objectMapper.readTree(addRes.getResponse().getContentAsString())
                .get("added").get(0).get("eventDishId").asLong();

        String validGeminiJson = """
                {
                  "overallConfidence": "LOW",
                  "items": [
                    {
                      "eventDishId": %d,
                      "dishId": %d,
                      "estimatedConsumption": 38.500,
                      "unit": "KG",
                      "confidence": "LOW",
                      "reasoning": "Cold start baseline for 200 guests",
                      "assumptions": ["Standard buffet portioning"]
                    }
                  ]
                }
                """.formatted(eventDish1, dish1);
        GEMINI_HANDLER.set(prompt -> validGeminiJson);

        mockMvc.perform(post("/api/events/" + eventId + "/predictions")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.isLatest").value(true))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.predictionBasis").value("COLD_START"))
                .andExpect(jsonPath("$.items[0].estimatedConsumption").value(38.5));

        mockMvc.perform(get("/api/events/" + eventId + "/predictions/latest")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stale").value(false))
                .andExpect(jsonPath("$.version").value(1));

        // Failure on v2 persists FAILED row without retiring v1
        GEMINI_HANDLER.set(prompt -> {
            throw new CoreApiException(HttpStatus.BAD_GATEWAY, CoreErrorCodes.AI_PROVIDER_FAILED, "Timeout");
        });

        mockMvc.perform(post("/api/events/" + eventId + "/predictions")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_PROVIDER_FAILED"));

        Prediction latestAfterFail = predictionRepository.findAll().stream()
                .filter(p -> p.getEventId().equals(eventId) && p.isLatest())
                .findFirst().orElseThrow();
        assertThat(latestAfterFail.getVersion()).isEqualTo(1);
        assertThat(predictionRepository.findAll().stream()
                .filter(p -> p.getEventId().equals(eventId) && p.getStatus() == PredictionStatus.FAILED)
                .count()).isEqualTo(1);

        // Adding dish2 after prediction sets addedAfterPrediction=true and marks prediction stale
        mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dishes\":[{\"dishId\":" + dish2 + ",\"unplanned\":true}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.added[0].addedAfterPrediction").value(true))
                .andExpect(jsonPath("$.added[0].unplanned").value(true));

        mockMvc.perform(get("/api/events/" + eventId + "/predictions/latest")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stale").value(true));

        // Deleting referenced dish1 marks it REMOVED instead of hard deleting
        mockMvc.perform(delete("/api/events/" + eventId + "/dishes/" + eventDish1)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("MARKED_REMOVED"));
    }

    private long createDish(String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/dishes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"foodType\":\"VEG\",\"defaultUnit\":\"KG\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createEvent() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Tech Summit Dinner","eventDate":"2026-12-28","eventType":"CORPORATE",
                                 "mealType":"DINNER","servingStyle":"BUFFET","isFestivalOrHoliday":false,
                                 "expectedGuestCount":200,
                                 "plannedOtherCategoryCounts":{"starterCount":2,"dessertCount":2,"beverageCount":2,
                                 "saladCount":1,"accompanimentCount":1,"otherCount":0}}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
