package com.portfolio.controlling.model.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * Records an anomalous transaction flagged by the Python AI microservice's
 * {@code /detect-anomalies} endpoint (Isolation Forest model).
 *
 * <p>Anomalies surface transactions that deviate significantly from the typical
 * spending pattern of their cost centre — e.g. a single invoice ten times the
 * usual mean, or an expense posted on an unusual day of the week.
 */
@Entity
@Table(name = "anomalies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Anomaly {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The transaction identified as anomalous. */
    @Column(name = "transaction_id", nullable = false)
    private Long transactionId;

    /**
     * Qualitative severity level assigned by the anomaly detection model.
     * Expected values: {@code LOW}, {@code MEDIUM}, {@code HIGH}, {@code CRITICAL}.
     */
    @Column(name = "severity", nullable = false, length = 20)
    private String severity;

    /**
     * Machine-readable code categorising the type of anomaly.
     * Examples: {@code AMOUNT_SPIKE}, {@code UNUSUAL_DATE}, {@code DUPLICATE_SUSPICION}.
     * Used by downstream alerting and reporting pipelines.
     */
    @Column(name = "reason_code", nullable = false, length = 50)
    private String reasonCode;
}
