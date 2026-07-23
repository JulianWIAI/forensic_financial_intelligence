package com.portfolio.controlling.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.Map;

/**
 * Response payload returned by the Python FastAPI microservice's
 * {@code POST /detect-anomalies} endpoint and forwarded by
 * {@link com.portfolio.controlling.controller.AuditController} to the Chart.js UI.
 *
 * <p>Represents the complete Benford's Law forensic assessment for one cost centre:
 * the scalar MAE verdict, the full per-digit distribution breakdown (both reference
 * and observed), and an optional error string for insufficient-data cases.
 *
 * <p>Python returns snake_case JSON; {@link JsonProperty} maps each field to its
 * wire-format key without altering the global Jackson configuration.
 *
 * <p>Example JSON:
 * <pre>
 * {
 *   "cost_center_id": "CC-IT-042",
 *   "is_anomalous":   true,
 *   "mae":            0.0478,
 *   "expected_distribution": { "1": 0.3010, "2": 0.1761, ... },
 *   "actual_distribution":   { "1": 0.1450, "2": 0.1380, ... },
 *   "error":          null
 * }
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnomalyResponseDTO {

    /** Cost centre whose ledger was analysed — echoed from the request. */
    @JsonProperty("cost_center_id")
    private String costCenterId;

    /**
     * {@code true} when the MAE between actual and Benford's expected distribution
     * exceeds the 3 % detection threshold — indicates potential numeric fabrication.
     */
    @JsonProperty("is_anomalous")
    private Boolean isAnomalous;

    /**
     * Mean Absolute Error between the observed and expected digit distributions.
     * {@code null} when the minimum sample size (100 transactions) was not met.
     */
    @JsonProperty("mae")
    private Double mae;

    /**
     * Benford's Law reference probabilities, keyed by digit string ("1"–"9").
     * These are constant across datasets (P(d) = log10(1 + 1/d)) and are included
     * in every response so the frontend can render the baseline line without
     * hard-coding the reference values in JavaScript.
     */
    @JsonProperty("expected_distribution")
    private Map<String, Double> expectedDistribution;

    /**
     * Observed leading-digit frequencies in the submitted transaction dataset,
     * keyed by digit string ("1"–"9").
     * Deviations from {@code expectedDistribution} are the visual evidence of
     * manipulation rendered by the Chart.js dashboard.
     */
    @JsonProperty("actual_distribution")
    private Map<String, Double> actualDistribution;

    /**
     * Human-readable explanation when the analysis could not be completed
     * (e.g. "Insufficient data: 42 transactions (minimum 100 required)").
     * {@code null} on success.
     */
    @JsonProperty("error")
    private String error;
}
