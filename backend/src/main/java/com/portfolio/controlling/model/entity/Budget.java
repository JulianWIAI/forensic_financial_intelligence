package com.portfolio.controlling.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Budget (Sollwert) approved for a specific cost centre, fiscal year, and quarter.
 *
 * <p>The controlling workflow compares {@code allocatedAmount} (Soll) against the sum
 * of {@link Transaction} amounts (Ist) to derive the budget variance:
 * <pre>
 *   Variance = allocatedAmount - SUM(transactions.amount)
 * </pre>
 * A negative variance indicates a budget overrun.
 */
@Entity
@Table(
    name = "budgets",
    // Enforce one budget record per cost centre / year / quarter combination
    uniqueConstraints = @UniqueConstraint(columnNames = {"cost_center_id", "fiscal_year", "quarter"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Foreign key to {@link CostCenter}.
     * Stored as a plain Long to keep the entity lightweight;
     * join queries are handled at the service layer.
     */
    @Column(name = "cost_center_id", nullable = false)
    private Long costCenterId;

    /** Four-digit fiscal year (e.g. 2025). */
    @Column(name = "fiscal_year", nullable = false)
    private Integer fiscalYear;

    /** Calendar quarter: 1 = Q1 (Jan–Mar) … 4 = Q4 (Oct–Dec). */
    @Column(name = "quarter", nullable = false)
    private Integer quarter;

    /**
     * Approved budget amount in the organisation's base currency (e.g. EUR).
     * Uses {@code BigDecimal} to avoid floating-point rounding in financial calculations.
     */
    @Column(name = "allocated_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal allocatedAmount;
}
