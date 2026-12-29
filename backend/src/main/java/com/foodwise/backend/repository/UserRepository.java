package com.foodwise.backend.repository;

import com.foodwise.backend.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for User persistence and lookup operations.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    @EntityGraph(attributePaths = "organization")
    Optional<User> findWithOrganizationByEmail(String email);

    boolean existsByEmail(String email);

    @Query("select u.organization.id from User u where u.id = :userId")
    Optional<Long> findOrganizationIdById(@Param("userId") Long userId);
}
