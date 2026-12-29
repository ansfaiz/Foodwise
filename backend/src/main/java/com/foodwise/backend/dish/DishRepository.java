package com.foodwise.backend.dish;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DishRepository extends JpaRepository<Dish, Long> {

    Optional<Dish> findByIdAndOrganizationId(Long id, Long organizationId);

    List<Dish> findByOrganizationIdOrderByNameAsc(Long organizationId);

    List<Dish> findByOrganizationIdAndActiveOrderByNameAsc(Long organizationId, boolean active);

    boolean existsByOrganizationIdAndNormalizedName(Long organizationId, String normalizedName);

    boolean existsByOrganizationIdAndNormalizedNameAndIdNot(Long organizationId, String normalizedName, Long id);

    List<Dish> findByOrganizationIdAndIdIn(Long organizationId, List<Long> ids);
}
