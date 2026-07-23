package com.portfolio.controlling.repository;

import com.portfolio.controlling.model.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Spring Data JPA repository for {@link Transaction} entities.
 *
 * <p>Exposes both derived query methods (for list retrieval) and a custom
 * JPQL query for the SUM aggregation used in variance calculation.
 */
@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /**
     * Fetches all transactions for a cost centre within a date range.
     * The service layer maps these to {@link com.portfolio.controlling.model.dto.PredictionRequestDTO.TransactionDataPoint}
     * before forwarding them to the Python microservice.
     */
    List<Transaction> findByCostCenterIdAndTransactionDateBetweenOrderByTransactionDateAsc(
            Long costCenterId,
            LocalDate from,
            LocalDate to
    );

    /**
     * Returns all transactions for a cost centre regardless of date.
     * Used to build the full historical series for ML training.
     */
    List<Transaction> findByCostCenterIdOrderByTransactionDateAsc(Long costCenterId);

    /**
     * Aggregates actual spend (Istwert) for a cost centre within a date window.
     *
     * <p>This is the core database query for Soll/Ist comparison:
     * <pre>
     *   Variance = Budget.allocatedAmount - SUM(transactions.amount)
     * </pre>
     * Returns 0 when no transactions exist to avoid null-pointer in arithmetic.
     */
    @Query("""
            SELECT COALESCE(SUM(t.amount), 0)
            FROM   Transaction t
            WHERE  t.costCenterId      = :costCenterId
              AND  t.transactionDate   BETWEEN :from AND :to
            """)
    BigDecimal sumAmountByCostCenterAndDateRange(
            @Param("costCenterId") Long costCenterId,
            @Param("from")         LocalDate from,
            @Param("to")           LocalDate to
    );
}
