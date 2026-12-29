package com.foodwise.backend.dish;

import com.foodwise.backend.common.tenant.TenantContextService;
import com.foodwise.backend.dish.dto.CreateDishRequest;
import com.foodwise.backend.dish.dto.DishResponse;
import com.foodwise.backend.dish.dto.UpdateDishRequest;
import com.foodwise.backend.event.EventDishRepository;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class DishService {

    private final DishRepository dishRepository;
    private final EventDishRepository eventDishRepository;
    private final TenantContextService tenantContextService;

    @Transactional
    public DishResponse createDish(CreateDishRequest request) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        validateCategory(request.category());

        String trimmedName = request.name().trim();
        String normalizedName = normalizeName(trimmedName);
        if (dishRepository.existsByOrganizationIdAndNormalizedName(orgId, normalizedName)) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.DUPLICATE_RESOURCE,
                    "A dish with this name already exists.");
        }

        Dish dish = Dish.builder()
                .organizationId(orgId)
                .name(trimmedName)
                .normalizedName(normalizedName)
                .category(DishCategory.MAIN_COURSE)
                .foodType(request.foodType())
                .tasteTags(normalizeTags(request.tasteTags()))
                .defaultUnit(request.defaultUnit())
                .standardPortionQty(request.standardPortionQty())
                .description(request.description() != null ? request.description().trim() : null)
                .active(true)
                .build();

        return DishResponse.from(dishRepository.save(dish));
    }

    @Transactional(readOnly = true)
    public List<DishResponse> listDishes(Boolean active) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        List<Dish> dishes = active != null
                ? dishRepository.findByOrganizationIdAndActiveOrderByNameAsc(orgId, active)
                : dishRepository.findByOrganizationIdOrderByNameAsc(orgId);
        return dishes.stream().map(DishResponse::from).toList();
    }

    @Transactional
    public DishResponse updateDish(Long id, UpdateDishRequest request) {
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        validateCategory(request.category());

        Dish dish = dishRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new CoreApiException(HttpStatus.NOT_FOUND, CoreErrorCodes.RESOURCE_NOT_FOUND,
                        "Dish not found."));

        String trimmedName = request.name().trim();
        String normalizedName = normalizeName(trimmedName);
        if (dishRepository.existsByOrganizationIdAndNormalizedNameAndIdNot(orgId, normalizedName, id)) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.DUPLICATE_RESOURCE,
                    "A dish with this name already exists.");
        }

        if (dish.getDefaultUnit() != request.defaultUnit()
                && eventDishRepository.existsByDishIdAndOrganizationId(id, orgId)) {
            throw new CoreApiException(HttpStatus.CONFLICT, CoreErrorCodes.DEFAULT_UNIT_LOCKED,
                    "defaultUnit cannot be changed once the dish is referenced by an event.");
        }

        dish.setName(trimmedName);
        dish.setNormalizedName(normalizedName);
        dish.setFoodType(request.foodType());
        dish.setTasteTags(normalizeTags(request.tasteTags()));
        dish.setDefaultUnit(request.defaultUnit());
        dish.setStandardPortionQty(request.standardPortionQty());
        dish.setDescription(request.description() != null ? request.description().trim() : null);
        dish.setActive(request.active());

        return DishResponse.from(dishRepository.save(dish));
    }

    private void validateCategory(DishCategory category) {
        if (category != null && category != DishCategory.MAIN_COURSE) {
            throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                    "Only MAIN_COURSE dishes are supported.");
        }
    }

    private String normalizeName(String name) {
        return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private List<String> normalizeTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }
}
