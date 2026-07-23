package com.portfolio.controlling.ai;

import com.portfolio.controlling.model.dto.PredictionRequestDTO;
import com.portfolio.controlling.model.dto.PredictionResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Collections;
import java.util.List;

/**
 * HTTP client that delegates anomaly detection to the Python FastAPI microservice.
 *
 * <p>Sends the same {@link PredictionRequestDTO} (which carries the historical
 * transaction series) to {@code POST /detect-anomalies} and receives back a list
 * of {@link PredictionResponseDTO.AnomalyDTO} objects for any flagged transactions.
 *
 * <p>The Isolation Forest model in Python assigns each transaction a contamination
 * score; transactions outside the normal distribution are returned with a severity
 * level and a machine-readable reason code.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnomalyDetector {

    private final RestTemplate aiRestTemplate;

    /** Path segment of the Python FastAPI anomaly detection endpoint. */
    private static final String ANOMALY_ENDPOINT = "/detect-anomalies";

    /**
     * Submits the transaction history to the Python AI service for anomaly scoring.
     *
     * <p>Uses {@link ParameterizedTypeReference} to deserialise the JSON array response
     * into a typed {@code List<AnomalyDTO>} — necessary because generic types are erased
     * at runtime and {@code RestTemplate} needs explicit type information.
     *
     * @param request payload already built by {@link com.portfolio.controlling.service.VarianceAnalysisService}
     * @return list of detected anomalies; empty list if none found or service unavailable
     */
    public List<PredictionResponseDTO.AnomalyDTO> detectAnomalies(PredictionRequestDTO request) {
        log.debug("Sending anomaly detection request for costCenterId={}", request.getCostCenterId());

        try {
            HttpEntity<PredictionRequestDTO> httpEntity = new HttpEntity<>(request);

            ResponseEntity<List<PredictionResponseDTO.AnomalyDTO>> responseEntity =
                    aiRestTemplate.exchange(
                            ANOMALY_ENDPOINT,
                            HttpMethod.POST,
                            httpEntity,
                            new ParameterizedTypeReference<>() {}
                    );

            List<PredictionResponseDTO.AnomalyDTO> anomalies = responseEntity.getBody();

            if (anomalies == null) {
                return Collections.emptyList();
            }

            log.debug("Detected {} anomalies for costCenterId={}", anomalies.size(), request.getCostCenterId());
            return anomalies;

        } catch (RestClientException ex) {
            // Anomaly detection is non-critical: log the error and return empty list
            // so the variance analysis can still be served without AI augmentation
            log.warn("Anomaly detection service unavailable: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
