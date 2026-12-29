package com.foodwise.backend;

import com.foodwise.backend.dish.*;
import com.foodwise.backend.entity.Organization;
import com.foodwise.backend.entity.OrganizationType;
import com.foodwise.backend.entity.User;
import com.foodwise.backend.event.*;
import com.foodwise.backend.history.*;
import com.foodwise.backend.prediction.*;
import com.foodwise.backend.repository.OrganizationRepository;
import com.foodwise.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CoreEntityRepositoryTest {

    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private DishRepository dishRepository;
    @Autowired private EventRepository eventRepository;
    @Autowired private EventDishRepository eventDishRepository;
    @Autowired private PredictionRepository predictionRepository;
    @Autowired private PredictionItemRepository predictionItemRepository;
    @Autowired private HistoricalConsumptionRecordRepository hcrRepository;

    @Test
    void persistsAndQueriesAllSixCoreEntitiesWithJsonbAndLocking() {
        Organization org = organizationRepository.save(Organization.builder()
                .organizationName("Test Caterers")
                .organizationType(OrganizationType.CATERING)
                .addressLine("123 Main St")
                .city("Pune")
                .country("IN")
                .build());
        User user = userRepository.save(User.builder()
                .organization(org)
                .fullName("Chef Test")
                .email("chef@testcaterers.com")
                .passwordHash("hashed")
                .build());

        assertThat(userRepository.findOrganizationIdById(user.getId())).contains(org.getId());

        Dish dish = dishRepository.save(Dish.builder()
                .organizationId(org.getId())
                .name("Paneer Butter Masala")
                .normalizedName("paneer butter masala")
                .category(DishCategory.MAIN_COURSE)
                .foodType(FoodType.VEG)
                .tasteTags(List.of("rich", "creamy"))
                .defaultUnit(CanonicalUnit.KG)
                .standardPortionQty(new BigDecimal("0.150"))
                .build());

        assertThat(dishRepository.existsByOrganizationIdAndNormalizedName(org.getId(), "paneer butter masala")).isTrue();
        assertThat(dishRepository.findByIdAndOrganizationId(dish.getId(), org.getId())).isPresent();

        Instant now = Instant.parse("2026-12-20T10:00:00Z");
        Event event = eventRepository.save(Event.builder()
                .organizationId(org.getId())
                .createdByUserId(user.getId())
                .name("Annual Gala")
                .eventDate(LocalDate.of(2026, 12, 25))
                .eventType(EventType.BANQUET)
                .mealType(MealType.DINNER)
                .servingStyle(ServingStyle.BUFFET)
                .expectedGuestCount(200)
                .plannedMenuSnapshot(Map.of("startersCount", 3, "dessertsCount", 2))
                .plannedSnapshotCapturedAt(now)
                .build());

        assertThat(eventRepository.lockByIdAndOrg(event.getId(), org.getId())).isPresent();

        EventDish ed = eventDishRepository.save(EventDish.builder()
                .organizationId(org.getId())
                .eventId(event.getId())
                .dishId(dish.getId())
                .unit(CanonicalUnit.KG)
                .plannedPortionQty(new BigDecimal("0.150"))
                .build());

        assertThat(eventDishRepository.existsByDishIdAndOrganizationId(dish.getId(), org.getId())).isTrue();
        assertThat(eventDishRepository.isReferencedByPredictionOrHistory(ed.getId(), org.getId())).isFalse();

        Prediction p1 = predictionRepository.save(Prediction.builder()
                .organizationId(org.getId())
                .eventId(event.getId())
                .requestedByUserId(user.getId())
                .version(1)
                .latest(true)
                .status(PredictionStatus.SUCCESS)
                .predictionBasis(PredictionBasis.COLD_START)
                .historicalRecordsUsed(0)
                .expectedGuestCountSnapshot(200)
                .plannedMenuSnapshot(event.getPlannedMenuSnapshot())
                .modelName("gemini-2.5-flash")
                .overallConfidence(ConfidenceLevel.LOW)
                .generatedAt(now)
                .build());

        PredictionItem item = predictionItemRepository.save(PredictionItem.builder()
                .organizationId(org.getId())
                .eventId(event.getId())
                .predictionId(p1.getId())
                .eventDishId(ed.getId())
                .dishId(dish.getId())
                .estimatedConsumption(new BigDecimal("30.500"))
                .unit(CanonicalUnit.KG)
                .confidence(ConfidenceLevel.LOW)
                .assumptions(List.of("Cold start estimate"))
                .build());

        assertThat(eventDishRepository.isReferencedByPredictionOrHistory(ed.getId(), org.getId())).isTrue();

        int retired = predictionRepository.retireLatest(org.getId(), event.getId(), now.plusSeconds(60));
        assertThat(retired).isEqualTo(1);
        assertThat(predictionRepository.findMaxVersionByEventId(event.getId(), org.getId())).isEqualTo(1);

        HistoricalConsumptionRecord hcr = hcrRepository.save(HistoricalConsumptionRecord.builder()
                .organizationId(org.getId())
                .eventId(event.getId())
                .dishId(dish.getId())
                .eventDishId(ed.getId())
                .predictionId(p1.getId())
                .predictionItemId(item.getId())
                .predictionVersion(1)
                .featureSource(FeatureSource.PREDICTION_SNAPSHOT)
                .featuresCapturedAt(now)
                .featuresCutoffAt(now.plusSeconds(3600))
                .featuresVerifiedPreEvent(true)
                .eventDate(LocalDate.of(2026, 12, 25))
                .dayOfWeek((short) 5)
                .monthOfYear((short) 12)
                .eventType(EventType.BANQUET)
                .mealType(MealType.DINNER)
                .servingStyle(ServingStyle.BUFFET)
                .foodType(FoodType.VEG)
                .tasteTags(List.of("rich", "creamy"))
                .canonicalUnit(CanonicalUnit.KG)
                .expectedGuestCount(200)
                .actualGuestCount(190)
                .guestCountVariance(-10)
                .plannedMenuSnapshot(event.getPlannedMenuSnapshot())
                .actualMenuSnapshot(event.getPlannedMenuSnapshot())
                .servingStatus(DishServingStatus.SERVED)
                .predictedConsumptionQty(new BigDecimal("30.500"))
                .preparedQuantity(new BigDecimal("32.000"))
                .actualConsumedQuantity(new BigDecimal("28.500"))
                .leftoverQuantity(new BigDecimal("3.500"))
                .mlEligible(true)
                .feedbackRevision(1)
                .feedbackSubmittedAt(now.plusSeconds(7200))
                .build());

        assertThat(hcr.getId()).isNotNull();
        var page = hcrRepository.searchRecords(org.getId(), true, true, dish.getId(), null, null, PageRequest.of(0, 10));
        assertThat(page.getTotalElements()).isEqualTo(1);
    }
}
