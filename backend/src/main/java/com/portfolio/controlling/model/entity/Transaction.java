package com.portfolio.controlling.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Represents a single actual expenditure (Ist-Buchung) posted against a cost centre.
 *
 * <p>Transactions are the raw financial data fed into:
 * <ol>
 *   <li>Variance calculation — summed per cost centre / quarter to produce the Ist figure</li>
 *   <li>Anomaly detection — individual transactions are scored by the Python AI microservice</li>
 * </ol>
 */
@Entity
@Table(name = "transactions", indexes = {
    // Index on cost_center_id speeds up SUM aggregation queries in VarianceAnalysisService
    @Index(name = "idx_tx_cost_center", columnList = "cost_center_id"),
    @Index(name = "idx_tx_date",        columnList = "transaction_date")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Cost centre this expenditure is charged to. */
    @Column(name = "cost_center_id", nullable = false)
    private Long costCenterId;

    /**
     * Monetary amount of the transaction (positive = expense, negative = credit note).
     * Stored as BigDecimal to maintain precision across aggregations.
     */
    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    /** Posting date used to determine which fiscal quarter this transaction belongs to. */
    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    /** Free-text booking description from the ERP system (e.g. "AWS Cloud Invoice Q3"). */
    @Column(name = "description", length = 500)
    private String description;
}
