package com.portfolio.controlling.service;

import com.portfolio.controlling.model.entity.Budget;
import com.portfolio.controlling.repository.BudgetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

/**
 * Application service responsible for budget (Sollwert) management.
 *
 * <p>Handles creation, retrieval, and update of {@link Budget} records.
 * Variance calculation logic lives in {@link VarianceAnalysisService} to honour
 * the single-responsibility principle — this service only manages persistence.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true) // default to read-only; mutating methods override
public class BudgetService {

    private final BudgetRepository budgetRepository;

    // ── Queries ──────────────────────────────────────────────────────────────

    /**
     * Returns the budget for the given primary key.
     *
     * @throws NoSuchElementException if no budget with that ID exists
     */
    public Budget findById(Long id) {
        return budgetRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Budget not found: " + id));
    }

    /**
     * Returns all budgets for a cost centre, sorted chronologically (year ASC, quarter ASC).
     * Used to build the historical series passed to the prediction engine.
     */
    public List<Budget> findByCostCenter(Long costCenterId) {
        return budgetRepository.findByCostCenterIdOrderByFiscalYearAscQuarterAsc(costCenterId);
    }

    /**
     * Looks up the budget for a specific cost centre, year, and quarter.
     *
     * @throws NoSuchElementException if the period has no budget entry yet
     */
    public Budget findForPeriod(Long costCenterId, int fiscalYear, int quarter) {
        return budgetRepository
                .findByCostCenterIdAndFiscalYearAndQuarter(costCenterId, fiscalYear, quarter)
                .orElseThrow(() -> new NoSuchElementException(
                        "No budget found for costCenter=%d year=%d Q%d"
                                .formatted(costCenterId, fiscalYear, quarter)));
    }

    /**
     * Returns all budgets for an organisation-wide fiscal-year report.
     */
    public List<Budget> findByFiscalYear(int fiscalYear) {
        return budgetRepository.findByFiscalYear(fiscalYear);
    }

    // ── Mutations ─────────────────────────────────────────────────────────────

    /**
     * Persists a new or updated budget record.
     *
     * <p>The database unique constraint on (costCenterId, fiscalYear, quarter) guarantees
     * that no duplicate period budgets can be created — the repository will throw a
     * {@code DataIntegrityViolationException} if violated.
     */
    @Transactional
    public Budget save(Budget budget) {
        return budgetRepository.save(budget);
    }

    /** Removes a budget record by ID. No-op if the ID does not exist. */
    @Transactional
    public void delete(Long id) {
        budgetRepository.deleteById(id);
    }
}
