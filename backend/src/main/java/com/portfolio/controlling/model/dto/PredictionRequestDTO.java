package com.portfolio.controlling.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Payload sent by the Java backend to the Python FastAPI microservice's
 * {@code POST /predict-variance} endpoint.
 *
 * <p>Contains all context the ML model needs to produce a year-end forecast:
 * the approved budget, the historical transaction timeline, and the target period.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PredictionRequestDTO {

    /** Cost centre for which the prediction is requested. */
    @NotNull
    private Long costCenterId;

    /** Budget record that defines the Soll figure. */
    @NotNull
    private Long budgetId;

    /** Approved budget amount (Soll) in the base currency. */
    @NotNull
    @Positive
    private BigDecimal allocatedAmount;

    /** Fiscal year of the budget period being analysed. */
    @NotNull
    private Integer fiscalYear;

    /** Quarter of the budget period (1–4). */
    @NotNull
    private Integer quarter;

    /**
     * Ordered list of historical transaction amounts for this cost centre.
     * The Python model uses this time-series to train its regression and
     * extrapolate projected year-end spend.
     */
    private List<TransactionDataPoint> historicalTransactions;

    /**
     * Nested DTO representing a single data point in the historical spend time-series.
     * Kept flat (amount + day-of-year offset) to minimise serialisation complexity.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TransactionDataPoint {

        /** Transaction amount in the base currency. */
        private BigDecimal amount;

        /**
         * Day-of-year index (1–366) of the transaction date.
         * Used as the x-axis feature in the regression model.
         */
        private Integer dayOfYear;

        /** Original transaction description, forwarded for anomaly context. */
        private String description;
    }
}
