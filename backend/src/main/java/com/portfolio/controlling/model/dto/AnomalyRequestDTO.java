package com.portfolio.controlling.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.List;

/**
 * Request payload sent to the Python FastAPI microservice's
 * {@code POST /detect-anomalies} endpoint.
 *
 * <p>Groups a batch of {@link TransactionDTO}s under their owning cost centre so
 * the {@link com.portfolio.controlling.ai.model.ForensicAnomalyEngine} can perform
 * the Benford analysis at the correct organisational level.
 *
 * <p>The {@code cost_center_id} field is a {@link String} to match the broader ERP
 * data model where cost centre codes are alphanumeric (e.g. {@code "CC-IT-042"}).
 * The Java entity uses a {@code Long} surrogate key, so callers should stringify it
 * before populating this DTO.
 *
 * <p>JSON contract (snake_case) enforced via {@link JsonProperty}:
 * <pre>
 * {
 *   "cost_center_id": "CC-IT-042",
 *   "transactions": [ { "id": "...", "amount": 1250.0, "description": "..." } ]
 * }
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnomalyRequestDTO {

    /** Alphanumeric cost centre code routed to the Python Benford engine. */
    @JsonProperty("cost_center_id")
    private String costCenterId;

    /**
     * Transaction batch to be analysed.
     * The Python engine requires a minimum of 100 entries for statistical significance;
     * requests with fewer entries receive an error response (not an HTTP 4xx).
     */
    @JsonProperty("transactions")
    private List<TransactionDTO> transactions;
}
