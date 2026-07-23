package com.portfolio.controlling.ai;

import com.portfolio.controlling.model.dto.AnomalyRequestDTO;
import com.portfolio.controlling.model.dto.AnomalyResponseDTO;
import com.portfolio.controlling.model.dto.TransactionDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * HTTP client that calls the Python FastAPI microservice's Benford's Law
 * {@code /detect-anomalies} endpoint.
 *
 * <p>Unlike {@link PredictionEngine} and the legacy {@link AnomalyDetector} (which
 * both use the {@code aiRestTemplate} bean that has the base URL pre-attached),
 * this client injects the plain {@code restTemplate} bean and constructs the full
 * target URL from the {@code ai.service.base-url} property.  This approach gives
 * the client explicit ownership of its URL contract — useful when the Python
 * endpoint versioning diverges from the prediction API.
 *
 * <p>Two-bean ambiguity resolution: Spring matches the constructor parameter name
 * {@code restTemplate} to the bean named {@code restTemplate} declared in
 * {@link com.portfolio.controlling.ControllingApplication}.  No {@code @Qualifier}
 * is needed because Lombok's {@code @RequiredArgsConstructor} preserves the field
 * name in the generated constructor parameter.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiServiceClient {

    /**
     * Plain RestTemplate (no base URL pre-configured).
     * Bean name {@code "restTemplate"} matches the parameter name; Spring injects it
     * ahead of the separately named {@code aiRestTemplate} bean.
     */
    private final RestTemplate restTemplate;

    /**
     * Base URL of the Python AI microservice.
     * Injected as a non-final field via {@code @Value} (field injection runs after
     * constructor injection, so the final {@code restTemplate} is already set).
     * Defaults to {@code http://localhost:8000} in {@code application.properties}.
     */
    @Value("${ai.service.base-url}")
    private String aiServiceBaseUrl;

    /** Path segment appended to the base URL to reach the Benford detection endpoint. */
    private static final String DETECT_ANOMALIES_PATH = "/detect-anomalies";

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Submits a batch of transactions to the Python microservice for Benford's Law
     * analysis and returns the forensic assessment result.
     *
     * <p>The Python service requires at minimum 100 transactions for the MAE to be
     * statistically meaningful; it responds with an error explanation (not an HTTP
     * error) when the threshold is not met — the caller can inspect
     * {@link AnomalyResponseDTO#getError()} to detect this case.
     *
     * @param costCenterId  alphanumeric cost centre code (matches Python's expectation)
     * @param transactions  ordered list of transaction DTOs to analyse
     * @return {@link AnomalyResponseDTO} populated with the forensic verdict
     * @throws RestClientException if the Python service is unreachable or returns a
     *                             non-2xx status — callers should handle this and
     *                             degrade gracefully rather than propagating a 500
     */
    public AnomalyResponseDTO analyzeCostCenter(
            String costCenterId,
            List<TransactionDTO> transactions) {

        // Build the full endpoint URL from the injected base URL
        String url = aiServiceBaseUrl + DETECT_ANOMALIES_PATH;

        // Assemble the request payload in the shape the Python Pydantic model expects
        AnomalyRequestDTO request = AnomalyRequestDTO.builder()
                .costCenterId(costCenterId)
                .transactions(transactions)
                .build();

        log.debug("Sending Benford analysis to {} — costCenter={} transactions={}",
                url, costCenterId, transactions.size());

        try {
            // RestTemplate serialises request to JSON and deserialises the body
            // to AnomalyResponseDTO using the @JsonProperty snake_case mappings
            AnomalyResponseDTO response = restTemplate.postForObject(
                    url, request, AnomalyResponseDTO.class);

            if (response == null) {
                // A null body on a 2xx response indicates an unexpected 204 or empty body
                throw new RestClientException(
                        "Python /detect-anomalies returned an empty response body for costCenter="
                                + costCenterId);
            }

            log.debug("Benford result — costCenter={} isAnomalous={} mae={}",
                    costCenterId, response.getIsAnomalous(), response.getMae());

            return response;

        } catch (RestClientException ex) {
            // Log with full URL in the message so ops can pinpoint connectivity issues
            log.error("AI service call failed [{}]: {}", url, ex.getMessage());
            throw ex; // re-throw so callers can decide on their own degradation strategy
        }
    }
}
