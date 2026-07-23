package com.portfolio.controlling.repository;

import com.portfolio.controlling.model.entity.Budget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Budget} entities.
 *
 * <p>Provides derived query methods that match the controlling workflow's
 * most common access patterns: look up budgets by cost centre, year, and quarter.
 */
@Repository
public interface BudgetRepository extends JpaRepository<Budget, Long> {

    /**
     * Returns all budgets for a given cost centre, ordered chronologically.
     * Used by the variance analysis service to build a multi-period comparison.
     */
    List<Budget> findByCostCenterIdOrderByFiscalYearAscQuarterAsc(Long costCenterId);

    /**
     * Finds the unique budget for a specific cost centre, year, and quarter.
     * The database enforces a unique constraint on this triple — the result is
     * either present or absent, never a list.
     */
    Optional<Budget> findByCostCenterIdAndFiscalYearAndQuarter(
            Long costCenterId,
            Integer fiscalYear,
            Integer quarter
    );

    /**
     * Returns all budget records for a given fiscal year across all cost centres.
     * Useful for organisation-wide variance reports.
     */
    List<Budget> findByFiscalYear(Integer fiscalYear);
}
