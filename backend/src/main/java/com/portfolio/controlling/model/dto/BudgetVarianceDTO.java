package com.portfolio.controlling.model.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * API response object surfacing the complete controlling view for a single budget period.
 *
 * <p>Combines the Soll/Ist comparison with AI-generated forecasts and anomaly flags
 * so that a frontend dashboard or BI tool can render all relevant information in one call.
 *
 * <p>Variance formula (Abweichung):
 * <pre>
 *   variance        = allocatedAmount - actualSpend
 *   variancePercent = (variance / allocatedAmount) * 100
 * </pre>
 * A negative {@code variance} signals a budget overrun (Überziehung).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetVarianceDTO {

    /** ID of the cost centre this variance belongs to. */
    private Long costCenterId;

    /** Name of the cost centre (denormalised for API convenience). */
    private String costCenterName;

    /** ID of the underlying {@link com.portfolio.controlling.model.entity.Budget} record. */
    private Long budgetId;

    /** Approved budget for the period (Sollwert). */
    private BigDecimal allocatedAmount;

    /** Sum of posted transactions for the period (Istwert). */
    private BigDecimal actualSpend;

    /**
     * Absolute variance: {@code allocatedAmount - actualSpend}.
     * Negative = overrun; positive = underspend.
     */
    private BigDecimal variance;

    /**
     * Relative variance as a percentage of the allocated amount.
     * Rounded to two decimal places.
     */
    private BigDecimal variancePercent;

    /** Fiscal year this variance covers. */
    private Integer fiscalYear;

    /** Quarter this variance covers (1–4). */
    private Integer quarter;

    /**
     * AI-generated predictions for projected year-end overrun.
     * May be empty if no prediction has been requested yet.
     */
    private List<PredictionResponseDTO> predictions;
}
