package com.portfolio.controlling.ai;

import com.portfolio.controlling.model.dto.PredictionRequestDTO;
import com.portfolio.controlling.model.dto.PredictionResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * HTTP client that delegates variance forecasting to the Python FastAPI microservice.
 *
 * <p>Sends a {@code POST /predict-variance} request carrying the cost centre's
 * historical transaction series and receives back a projected year-end overrun
 * with a confidence score.
 *
 * <p>The {@link RestTemplate} bean is pre-configured with the AI service base URL
 * by {@link com.portfolio.controlling.config.AppConfig} so this component only
 * provides the path segment.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PredictionEngine {

    /** Injected via constructor — bean name matches the qualifier in AppConfig. */
    private final RestTemplate aiRestTemplate;

    /** Path segment of the Python FastAPI endpoint (base URL is in the RestTemplate). */
    private static final String PREDICT_ENDPOINT = "/predict-variance";

    /**
     * Calls the Python microservice to obtain a year-end spending forecast.
     *
     * @param request DTO containing the budget and historical transaction series
     * @return prediction response with {@code predictedOverrun} and {@code confidenceScore}
     * @throws RestClientException if the Python service is unreachable or returns an error
     */
    public PredictionResponseDTO requestPrediction(PredictionRequestDTO request) {
        log.debug("Sending prediction request to {} for budgetId={}", PREDICT_ENDPOINT, request.getBudgetId());

        // RestTemplate serialises `request` to JSON and deserialises the response to the DTO
        PredictionResponseDTO response = aiRestTemplate.postForObject(
                PREDICT_ENDPOINT,
                request,
                PredictionResponseDTO.class
        );

        if (response == null) {
            // Null response indicates a 204 or unexpected empty body from the AI service
            throw new RestClientException(
                    "Python prediction service returned an empty response for budgetId=" + request.getBudgetId());
        }

        log.debug("Received prediction: overrun={} confidence={}",
                response.getPredictedOverrun(), response.getConfidenceScore());
        return response;
    }
}
