package com.foodwise.backend;

import com.foodwise.backend.event.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DishAndEventIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EventRepository eventRepository;

    private String tokenOrgA;
    private String tokenOrgB;

    @BeforeEach
    void setUp() throws Exception {
        tokenOrgA = registerAndGetToken("orgA-" + UUID.randomUUID() + "@foodwise.test", "Org A");
        tokenOrgB = registerAndGetToken("orgB-" + UUID.randomUUID() + "@foodwise.test", "Org B");
    }

    @Test
    void dishCrudTenantIsolationAndUnitLock() throws Exception {
        mockMvc.perform(get("/api/dishes")).andExpect(status().isUnauthorized());

        MvcResult createRes = mockMvc.perform(post("/api/dishes")
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Paneer Butter Masala","foodType":"VEG","tasteTags":["SAVORY","SPICY"],
                                 "defaultUnit":"KG","standardPortionQty":0.220,"description":"House recipe"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("MAIN_COURSE"))
                .andExpect(jsonPath("$.defaultUnit").value("KG"))
                .andReturn();
        long dishId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate normalized name in same org -> 409
        mockMvc.perform(post("/api/dishes")
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  paneer   butter masala ","foodType":"VEG",
                                 "defaultUnit":"KG","standardPortionQty":0.220}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));

        // Tenant isolation: Org B cannot see or update Org A's dish
        mockMvc.perform(get("/api/dishes")
                        .header("Authorization", "Bearer " + tokenOrgB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(put("/api/dishes/" + dishId)
                        .header("Authorization", "Bearer " + tokenOrgB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Hijacked","foodType":"VEG","defaultUnit":"KG","active":true}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // Create event and attach dish -> defaultUnit becomes locked
        long eventId = createSampleEvent(tokenOrgA);
        mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dishes\":[{\"dishId\":" + dishId + ",\"plannedPortionQty\":0.220}]}") )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.added[0].unit").value("KG"));

        mockMvc.perform(put("/api/dishes/" + dishId)
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Paneer Butter Masala","foodType":"VEG","tasteTags":["SAVORY"],
                                 "defaultUnit":"L","standardPortionQty":0.200,"active":true}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEFAULT_UNIT_LOCKED"));
    }

    @Test
    void eventLifecycleSnapshotIdempotencyAndDishValidation() throws Exception {
        long dishId = createSampleDish(tokenOrgA, "Dal Makhani", true);
        long archivedDishId = createSampleDish(tokenOrgA, "Old Dish", false);
        long orgBDishId = createSampleDish(tokenOrgB, "Org B Dish", true);

        long eventId = createSampleEvent(tokenOrgA);
        Instant initialCapturedAt = eventRepository.findById(eventId).orElseThrow().getPlannedSnapshotCapturedAt();

        // Identical PUT preserves plannedSnapshotCapturedAt
        String eventBody = """
                {"name":"Annual Banquet","eventDate":"2026-12-20","eventType":"BANQUET","mealType":"DINNER",
                 "servingStyle":"BUFFET","isFestivalOrHoliday":false,"expectedGuestCount":200,"notes":null,
                 "plannedOtherCategoryCounts":{"starterCount":3,"dessertCount":2,"beverageCount":2,
                 "saladCount":1,"accompanimentCount":1,"otherCount":0}}
                """;
        mockMvc.perform(put("/api/events/" + eventId)
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(eventId));

        Instant afterIdenticalPut = eventRepository.findById(eventId).orElseThrow().getPlannedSnapshotCapturedAt();
        assertThat(afterIdenticalPut).isEqualTo(initialCapturedAt);

        // PUT with mainCourseDishes must be rejected 400
        mockMvc.perform(put("/api/events/" + eventId)
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Annual Banquet","eventDate":"2026-12-20","eventType":"BANQUET","mealType":"DINNER",
                                 "servingStyle":"BUFFET","isFestivalOrHoliday":false,"expectedGuestCount":200,"notes":null,
                                 "plannedOtherCategoryCounts":{"starterCount":3,"dessertCount":2,"beverageCount":2,
                                 "saladCount":1,"accompanimentCount":1,"otherCount":0},"dishes":[]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        // Add dish with unit in request -> 400
        mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dishes\":[{\"dishId\":" + dishId + ",\"unit\":\"KG\"}]}") )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        // Add archived dish -> 400 DISH_ARCHIVED
        mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dishes\":[{\"dishId\":" + archivedDishId + "}]}") )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DISH_ARCHIVED"));

        // Add cross-org dish -> 404
        mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dishes\":[{\"dishId\":" + orgBDishId + "}]}") )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // Add valid dish & hard-delete unreferenced dish
        MvcResult addRes = mockMvc.perform(post("/api/events/" + eventId + "/dishes")
                        .header("Authorization", "Bearer " + tokenOrgA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dishes\":[{\"dishId\":" + dishId + ",\"plannedPortionQty\":0.160}]}") )
                .andExpect(status().isCreated())
                .andReturn();
        long eventDishId = objectMapper.readTree(addRes.getResponse().getContentAsString())
                .get("added").get(0).get("eventDishId").asLong();

        mockMvc.perform(delete("/api/events/" + eventId + "/dishes/" + eventDishId)
                        .header("Authorization", "Bearer " + tokenOrgA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("DELETED"));

        // Cancel event
        mockMvc.perform(post("/api/events/" + eventId + "/cancel")
                        .header("Authorization", "Bearer " + tokenOrgA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void eventPaginationSortingValidationAndTenantIsolation() throws Exception {
        // Unauthorized -> 401
        mockMvc.perform(get("/api/events")).andExpect(status().isUnauthorized());

        // Empty list
        mockMvc.perform(get("/api/events?page=0&size=20")
                        .header("Authorization", "Bearer " + tokenOrgA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.content").isEmpty());

        // Invalid page / size -> 400 VALIDATION_FAILED
        mockMvc.perform(get("/api/events?page=-1&size=20")
                        .header("Authorization", "Bearer " + tokenOrgA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(get("/api/events?page=0&size=0")
                        .header("Authorization", "Bearer " + tokenOrgA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(get("/api/events?page=0&size=501")
                        .header("Authorization", "Bearer " + tokenOrgA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        // Create 3 events for Org A and 1 for Org B
        long olderId = createEventWithDetails(tokenOrgA, "Older Event", "2026-12-10");
        long sameDateFirstId = createEventWithDetails(tokenOrgA, "Same Date First", "2026-12-25");
        long sameDateSecondId = createEventWithDetails(tokenOrgA, "Same Date Second", "2026-12-25");
        long orgBEventId = createEventWithDetails(tokenOrgB, "Org B Private Event", "2026-12-31");

        // Page 0, size 2 -> eventDate DESC, id DESC => [sameDateSecondId, sameDateFirstId]
        mockMvc.perform(get("/api/events?page=0&size=2")
                        .header("Authorization", "Bearer " + tokenOrgA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(sameDateSecondId))
                .andExpect(jsonPath("$.content[0].name").value("Same Date Second"))
                .andExpect(jsonPath("$.content[0].eventDate").value("2026-12-25"))
                .andExpect(jsonPath("$.content[0].expectedGuestCount").value(200))
                .andExpect(jsonPath("$.content[0].status").value("PLANNED"))
                .andExpect(jsonPath("$.content[1].id").value(sameDateFirstId));

        // Page 1, size 2 -> [olderId]
        mockMvc.perform(get("/api/events?page=1&size=2")
                        .header("Authorization", "Bearer " + tokenOrgA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(olderId));

        // Tenant isolation: Org B sees only its own event
        mockMvc.perform(get("/api/events?page=0&size=20")
                        .header("Authorization", "Bearer " + tokenOrgB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(orgBEventId))
                .andExpect(jsonPath("$.content[0].name").value("Org B Private Event"));
    }

    private long createEventWithDetails(String token, String name, String eventDate) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","eventDate":"%s","eventType":"BANQUET","mealType":"DINNER",
                                 "servingStyle":"BUFFET","isFestivalOrHoliday":false,"expectedGuestCount":200,"notes":null,
                                 "plannedOtherCategoryCounts":{"starterCount":3,"dessertCount":2,"beverageCount":2,
                                 "saladCount":1,"accompanimentCount":1,"otherCount":0}}
                                """.formatted(name, eventDate)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createSampleDish(String token, String name, boolean active) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/dishes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"foodType\":\"VEG\",\"defaultUnit\":\"KG\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long id = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
        if (!active) {
            mockMvc.perform(put("/api/dishes/" + id)
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"" + name + "\",\"foodType\":\"VEG\",\"defaultUnit\":\"KG\",\"active\":false}"))
                    .andExpect(status().isOk());
        }
        return id;
    }

    private long createSampleEvent(String token) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Annual Banquet","eventDate":"2026-12-20","eventType":"BANQUET","mealType":"DINNER",
                                 "servingStyle":"BUFFET","isFestivalOrHoliday":false,"expectedGuestCount":200,"notes":null,
                                 "plannedOtherCategoryCounts":{"starterCount":3,"dessertCount":2,"beverageCount":2,
                                 "saladCount":1,"accompanimentCount":1,"otherCount":0}}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private String registerAndGetToken(String email, String orgName) throws Exception {
        String regBody = """
                {
                  "fullName": "Test User",
                  "email": "%s",
                  "password": "Password123!",
                  "organization": {
                    "organizationName": "%s",
                    "organizationType": "CATERING",
                    "addressLine": "123 Food St",
                    "city": "Pune",
                    "country": "IN"
                  }
                }
                """.formatted(email, orgName);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regBody))
                .andExpect(status().isCreated());

        String loginBody = """
                {"email": "%s", "password": "Password123!"}
                """.formatted(email);
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(loginRes.getResponse().getContentAsString());
        return json.get("data").get("accessToken").asText();
    }
}
