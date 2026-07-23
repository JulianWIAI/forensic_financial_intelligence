package com.portfolio.controlling.model.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Response object returned by the Python FastAPI microservice and forwarded to
 * API consumers as part of {@link BudgetVarianceDTO#getPredictions()}.
 *
 * <p>Encapsulates both the variance forecast and any anomalies detected in the
 * same request, so the Java backend can persist both in a single workflow step.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PredictionResponseDTO {

    /**
     * Projected budget overrun at fiscal year-end (negative = projected surplus).
     * Expressed in the organisation's base currency.
     */
    private BigDecimal predictedOverrun;

    /**
     * Model confidence score in the range [0.0, 1.0].
     * Values below 0.5 indicate insufficient historical data for a reliable forecast.
     */
    private BigDecimal confidenceScore;

    /** Anomalies detected among the submitted transactions (may be empty). */
    private List<AnomalyDTO> anomalies;

    /**
     * Nested DTO describing a single anomalous transaction returned by the
     * Python {@code /detect-anomalies} endpoint.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AnomalyDTO {

        /** ID of the anomalous transaction (maps to {@link com.portfolio.controlling.model.entity.Transaction}). */
        private Long transactionId;

        /** Qualitative severity: {@code LOW}, {@code MEDIUM}, {@code HIGH}, {@code CRITICAL}. */
        private String severity;

        /**
         * Machine-readable anomaly category.
         * Examples: {@code AMOUNT_SPIKE}, {@code UNUSUAL_DATE}, {@code DUPLICATE_SUSPICION}.
         */
        private String reasonCode;

        /** Human-readable explanation produced by the Python model. */
        private String explanation;
    }
}
