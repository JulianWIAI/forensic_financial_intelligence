package com.portfolio.controlling.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

/**
 * Lightweight DTO representing a single ledger entry in the Benford's Law
 * analysis request sent to the Python FastAPI microservice.
 *
 * <p>The Python service expects snake_case JSON keys; {@link JsonProperty} bridges
 * the Java camelCase convention to the Python naming contract without altering
 * the global Jackson ObjectMapper configuration (which must remain camelCase for
 * all other Spring MVC endpoints).
 *
 * <p>The {@code id} field is a {@link String} to accommodate ERP systems that use
 * alphanumeric document numbers (e.g. {@code "INV-2025-00341"}).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionDTO {

    /**
     * Document or transaction reference number.
     * Passed through to the Python engine for row-level anomaly attribution.
     */
    @JsonProperty("id")
    private String id;

    /**
     * Monetary amount of the transaction (positive = debit, negative = credit).
     * The Benford engine extracts the leading digit from the absolute value.
     */
    @JsonProperty("amount")
    private Double amount;

    /** Free-text booking description forwarded for optional audit context. */
    @JsonProperty("description")
    private String description;
}
