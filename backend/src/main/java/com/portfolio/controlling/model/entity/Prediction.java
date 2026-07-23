package com.portfolio.controlling.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Persists the output of the Python AI microservice's {@code /predict-variance} endpoint.
 *
 * <p>A {@code Prediction} answers: "Given the spending trajectory so far, by how much will
 * this budget be over- or under-spent at year-end?"  The {@code confidenceScore} reflects
 * the regression model's R² on the training window used for this forecast.
 */
@Entity
@Table(name = "predictions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The budget this prediction was calculated for. */
    @Column(name = "budget_id", nullable = false)
    private Long budgetId;

    /**
     * Projected overrun amount (negative = projected surplus).
     * e.g. +12 500.00 means the AI expects spend to exceed budget by €12 500.
     */
    @Column(name = "predicted_overrun", nullable = false, precision = 15, scale = 2)
    private BigDecimal predictedOverrun;

    /**
     * Model confidence in the range [0.0, 1.0].
     * Derived from the regression model's R² score on historical data.
     */
    @Column(name = "confidence_score", nullable = false, precision = 5, scale = 4)
    private BigDecimal confidenceScore;

    /** Timestamp when this prediction was computed and persisted. */
    @Column(name = "calculated_at", nullable = false)
    private LocalDateTime calculatedAt;
}
