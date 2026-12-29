package com.foodwise.backend;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FeedbackAndHistoryIntegrationTest {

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

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        String email = "fb-" + UUID.randomUUID() + "@foodwise.test";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Feedback Chef",
                                  "email": "%s",
                                  "password": "Password123!",
                                  "organization": {
                                    "organizationName": "Feedback Kitchen",
                                    "organizationType": "CATERING",
                                    "addressLine": "99 History Rd",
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
    void partialFeedbackCompletionLineageLockAndHcrQuery() throws Exception {
        long dishId = createDish("Paneer Butter Masala");
        String futureDate = LocalDate.now().plusDays(10).toString();
        long eventId = createEvent(futureDate);

        MvcResult addRes = mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dishes\":[{\"dishId\":" + dishId + ",\"plannedPortionQty\":0.200}]}"))
                .andExpect(status().isCreated())
                .andReturn();
        long eventDishId = objectMapper.readTree(addRes.getResponse().getContentAsString())
                .get("added").get(0).get("eventDishId").asLong();

        GEMINI_HANDLER.set(prompt -> """
                {
                  "overallConfidence": "MEDIUM",
                  "items": [
                    {
                      "eventDishId": %d,
                      "dishId": %d,
                      "estimatedConsumption": 45.000,
                      "unit": "KG",
                      "confidence": "MEDIUM",
                      "reasoning": "Baseline",
                      "assumptions": []
                    }
                  ]
                }
                """.formatted(eventDishId, dishId));

        MvcResult predRes = mockMvc.perform(post("/api/events/" + eventId + "/predictions")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        long predictionId = objectMapper.readTree(predRes.getResponse().getContentAsString()).get("id").asLong();

        // Revision 0 -> missing predictionId rejected 400 PREDICTION_ID_REQUIRED
        mockMvc.perform(put("/api/events/" + eventId + "/feedback")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedFeedbackRevision\":0,\"actualGuestCount\":185}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PREDICTION_ID_REQUIRED"));

        // Partial feedback (rev 0 -> 1): sets guest count & prediction lineage, keeps status PREDICTED
        mockMvc.perform(put("/api/events/" + eventId + "/feedback")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedFeedbackRevision":0,"predictionId":%d,"actualGuestCount":185,
                                 "feedbackNotes":"Event ongoing"}
                                """.formatted(predictionId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedbackRevision").value(1))
                .andExpect(jsonPath("$.feedbackPredictionId").value(predictionId))
                .andExpect(jsonPath("$.status").value("PREDICTED"));

        // Stale revision -> 409 FEEDBACK_REVISION_CONFLICT
        mockMvc.perform(put("/api/events/" + eventId + "/feedback")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedFeedbackRevision\":0,\"feedbackNotes\":\"Retry\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FEEDBACK_REVISION_CONFLICT"))
                .andExpect(jsonPath("$.details.currentRevision").value(1));

        // Explicit null predictionId after lock -> 409 LINEAGE_LOCKED
        mockMvc.perform(put("/api/events/" + eventId + "/feedback")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedFeedbackRevision\":1,\"predictionId\":null,\"feedbackNotes\":\"Clear\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LINEAGE_LOCKED"));

        // Complete feedback (rev 1 -> 2) with G -> KG conversion and MASS_BALANCE_MISMATCH
        mockMvc.perform(put("/api/events/" + eventId + "/feedback")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedFeedbackRevision":1,
                                 "actualOtherCategoryCounts":{"starterCount":3,"dessertCount":2,"beverageCount":2,
                                   "saladCount":1,"accompanimentCount":1,"otherCount":0},
                                 "dishOutcomes":[{"eventDishId":%d,"servingStatus":"SERVED","unit":"G",
                                   "preparedQuantity":52000,"actualConsumedQuantity":43000,"leftoverQuantity":7500}]}
                                """.formatted(eventDishId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedbackRevision").value(2))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.dishOutcomes[0].actualConsumedQuantity").value(43.0));

        // Historical records API returns eligible HCR row
        mockMvc.perform(get("/api/historical-records?mlEligibleOnly=true&requirePredictionLineage=true&dishId=" + dishId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].isMlEligible").value(true))
                .andExpect(jsonPath("$.content[0].featureSource").value("PREDICTION_SNAPSHOT"))
                .andExpect(jsonPath("$.content[0].dataQualityFlags[0]").value("MASS_BALANCE_MISMATCH"));
    }

    @Test
    void noPredictionFeedbackLocksNullLineage() throws Exception {
        long dishId = createDish("Jeera Rice");
        long eventId = createEvent(LocalDate.now().plusDays(5).toString());

        MvcResult addRes = mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dishes\":[{\"dishId\":" + dishId + "}]}"))
                .andExpect(status().isCreated())
                .andReturn();
        long eventDishId = objectMapper.readTree(addRes.getResponse().getContentAsString())
                .get("added").get(0).get("eventDishId").asLong();

        mockMvc.perform(put("/api/events/" + eventId + "/feedback")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedFeedbackRevision":0,"actualGuestCount":100,
                                 "actualOtherCategoryCounts":{"starterCount":1,"dessertCount":1,"beverageCount":1,
                                   "saladCount":1,"accompanimentCount":1,"otherCount":0},
                                 "dishOutcomes":[{"eventDishId":%d,"servingStatus":"SERVED","actualConsumedQuantity":20.0}]}
                                """.formatted(eventDishId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.feedbackPredictionId").isEmpty());

        // Attempting to attach a predictionId to NULL-locked event -> 409 LINEAGE_LOCKED
        mockMvc.perform(put("/api/events/" + eventId + "/feedback")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedFeedbackRevision\":1,\"predictionId\":999}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LINEAGE_LOCKED"));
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

    private long createEvent(String eventDate) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Gala","eventDate":"%s","eventType":"BANQUET",
                                 "mealType":"DINNER","servingStyle":"BUFFET","isFestivalOrHoliday":false,
                                 "expectedGuestCount":200,
                                 "plannedOtherCategoryCounts":{"starterCount":3,"dessertCount":2,"beverageCount":2,
                                 "saladCount":1,"accompanimentCount":1,"otherCount":0}}
                                """.formatted(eventDate)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
