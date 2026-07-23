package com.portfolio.controlling.repository;

import com.portfolio.controlling.model.entity.CostCenter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for {@link CostCenter} entities.
 *
 * <p>Inherits full CRUD and pagination from {@link JpaRepository}.
 * Custom query methods follow Spring Data's derived-query naming convention.
 */
@Repository
public interface CostCenterRepository extends JpaRepository<CostCenter, Long> {

    /**
     * Looks up a cost centre by its unique name.
     * Used during data import to avoid creating duplicate entries.
     *
     * @param name exact cost centre name (case-sensitive)
     * @return an {@link Optional} containing the entity if found
     */
    Optional<CostCenter> findByName(String name);

    /**
     * Checks whether a cost centre with the given name already exists.
     * Cheaper than {@link #findByName} when only presence is needed.
     */
    boolean existsByName(String name);
}
