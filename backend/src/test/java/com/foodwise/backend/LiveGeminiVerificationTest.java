package com.foodwise.backend;

import com.foodwise.backend.ai.GeminiPredictionPayload;
import com.foodwise.backend.ai.GeminiResponseValidator;
import com.foodwise.backend.dish.CanonicalUnit;
import com.foodwise.backend.event.EventDish;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Live Gemini API verification test using native Spring AI ChatClient.
 * Runs only when GEMINI_API_KEY is present in the environment.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
class LiveGeminiVerificationTest {

    @Autowired private ChatClient chatClient;
    @Autowired private GeminiResponseValidator responseValidator;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Value("${spring.ai.google.genai.chat.options.model}")
    private String configuredModel;

    @Test
    void verifiesNativeSpringAiChatClientValidationAndTimeout() {
        assertThat(configuredModel).isEqualTo("gemini-3.5-flash-lite");

        String prompt = """
                You are FoodWise, a culinary consumption forecasting assistant.
                Return ONLY a valid JSON object matching this schema:
                {
                  "overallConfidence": "MEDIUM",
                  "items": [
                    {
                      "eventDishId": 1001,
                      "dishId": 501,
                      "estimatedConsumption": 28.5,
                      "unit": "KG",
                      "confidence": "MEDIUM",
                      "reasoning": "Test prediction for 150 guests.",
                      "assumptions": ["Buffet service"]
                    }
                  ]
                }
                Predict for eventDishId=1001, dishId=501, unit=KG, 150 guests, Paneer Butter Masala.
                """;

        var options = GoogleGenAiChatOptions.builder()
                .model(configuredModel)
                .temperature(0.2)
                .responseMimeType("application/json");

        long startNs = System.nanoTime();
        ChatResponse response = chatClient.prompt()
                .user(prompt)
                .options(options)
                .call()
                .chatResponse();
        long latencyMs = (System.nanoTime() - startNs) / 1_000_000L;

        String rawJson = response.getResult().getOutput().getText();
        Usage usage = response.getMetadata().getUsage();
        System.out.println("[LIVE_SPRING_AI_DIRECT] model=" + configuredModel
                + ", latencyMs=" + latencyMs
                + ", promptTokens=" + (usage != null ? usage.getPromptTokens() : null)
                + ", completionTokens=" + (usage != null ? usage.getCompletionTokens() : null)
                + ", totalTokens=" + (usage != null ? usage.getTotalTokens() : null));

        List<EventDish> expectedDishes = List.of(EventDish.builder()
                .id(1001L)
                .dishId(501L)
                .unit(CanonicalUnit.KG)
                .build());

        GeminiPredictionPayload parsed = responseValidator.parseAndValidate(rawJson, expectedDishes);
        assertThat(parsed.overallConfidence()).isNotNull();
        assertThat(parsed.items()).hasSize(1);
        assertThat(parsed.items().get(0).eventDishId()).isEqualTo(1001L);
        assertThat(parsed.items().get(0).dishId()).isEqualTo(501L);
        assertThat(parsed.items().get(0).unit()).isEqualTo(CanonicalUnit.KG);
        assertThat(parsed.items().get(0).estimatedConsumption()).isNotNegative();

        // Malformed / invalid response handling
        assertThatThrownBy(() -> responseValidator.parseAndValidate("{invalid-json", expectedDishes))
                .isInstanceOf(CoreApiException.class)
                .extracting("code").isEqualTo(CoreErrorCodes.AI_RESPONSE_INVALID);

        // 1ms timeout handling
        assertThatThrownBy(() -> CompletableFuture.supplyAsync(() ->
                        chatClient.prompt().user(prompt).options(options).call().chatResponse())
                .get(1L, TimeUnit.MILLISECONDS))
                .isInstanceOf(TimeoutException.class);
    }

    @Test
    void verifiesEndToEndPredictionWorkflowWithNativeSpringAi() throws Exception {
        String email = "live-springai-" + UUID.randomUUID() + "@foodwise.test";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Live SpringAI Tester",
                                  "email": "%s",
                                  "password": "Password123!",
                                  "organization": {
                                    "organizationName": "Live SpringAI Kitchen",
                                    "organizationType": "CATERING",
                                    "addressLine": "101 Native Way",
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
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();

        long dish1 = createDish(token, "Paneer Butter Masala", "VEG", "KG");
        long dish2 = createDish(token, "Dal Tadka", "VEG", "L");
        long eventId = createEvent(token, LocalDate.now().plusDays(7).toString());

        mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dishes":[
                                  {"dishId":%d,"plannedPortionQty":0.180},
                                  {"dishId":%d,"plannedPortionQty":0.150}
                                ]}
                                """.formatted(dish1, dish2)))
                .andExpect(status().isCreated());

        long startNs = System.nanoTime();
        MvcResult predRes = mockMvc.perform(post("/api/events/" + eventId + "/predictions")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.isLatest").value(true))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.predictionBasis").value("COLD_START"))
                .andExpect(jsonPath("$.modelName").value(configuredModel))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andReturn();
        long e2eLatencyMs = (System.nanoTime() - startNs) / 1_000_000L;

        System.out.println("[LIVE_SPRING_AI_E2E] latencyMs=" + e2eLatencyMs
                + ", response=" + predRes.getResponse().getContentAsString());

        mockMvc.perform(get("/api/events/" + eventId + "/predictions/latest")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.stale").value(false))
                .andExpect(jsonPath("$.items.length()").value(2));
    }

    private long createDish(String token, String name, String foodType, String unit) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/dishes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","foodType":"%s","defaultUnit":"%s"}
                                """.formatted(name, foodType, unit)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createEvent(String token, String eventDate) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Live SpringAI Verification Banquet","eventDate":"%s",
                                 "eventType":"BANQUET","mealType":"DINNER","servingStyle":"BUFFET",
                                 "isFestivalOrHoliday":false,"expectedGuestCount":150,
                                 "plannedOtherCategoryCounts":{"starterCount":3,"dessertCount":2,
                                 "beverageCount":2,"saladCount":1,"accompanimentCount":1,"otherCount":0}}
                                """.formatted(eventDate)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
