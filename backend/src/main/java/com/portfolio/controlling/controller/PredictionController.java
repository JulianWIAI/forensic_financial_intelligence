package com.portfolio.controlling.controller;

import com.portfolio.controlling.model.dto.BudgetVarianceDTO;
import com.portfolio.controlling.service.VarianceAnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;

/**
 * REST controller exposing variance analysis and AI prediction endpoints.
 *
 * <p>Base path: {@code /api/predictions}
 *
 * <p>Provides two analysis modes:
 * <ol>
 *   <li><b>Variance only</b> ({@code /variance}) — fast path, no AI call.</li>
 *   <li><b>Variance + AI forecast</b> ({@code /variance/ai}) — calls the Python service.</li>
 * </ol>
 */
@Slf4j
@RestController
@RequestMapping("/api/predictions")
@RequiredArgsConstructor
public class PredictionController {

    private final VarianceAnalysisService varianceAnalysisService;

    /**
     * Computes the Soll/Ist variance for a cost centre and period without AI augmentation.
     * Useful for dashboards that need fast, non-blocking responses.
     *
     * <pre>GET /api/predictions/variance?costCenterId=1&fiscalYear=2025&quarter=2</pre>
     *
     * @param costCenterId target cost centre ID
     * @param fiscalYear   four-digit fiscal year
     * @param quarter      quarter number 1–4
     * @return {@link BudgetVarianceDTO} with empty {@code predictions} list
     */
    @GetMapping("/variance")
    public ResponseEntity<BudgetVarianceDTO> getVariance(
            @RequestParam Long    costCenterId,
            @RequestParam Integer fiscalYear,
            @RequestParam Integer quarter) {

        log.info("Variance request: costCenter={} Q{}/{}", costCenterId, quarter, fiscalYear);
        BudgetVarianceDTO result = varianceAnalysisService.computeVariance(
                costCenterId, fiscalYear, quarter);
        return ResponseEntity.ok(result);
    }

    /**
     * Runs the full controlling workflow: variance calculation + AI prediction + anomaly detection.
     *
     * <p>If the Python AI microservice is unavailable, falls back gracefully to a variance-only
     * response rather than returning a 5xx error to the client.
     *
     * <pre>POST /api/predictions/variance/ai?costCenterId=1&fiscalYear=2025&quarter=2</pre>
     *
     * @param costCenterId target cost centre ID
     * @param fiscalYear   four-digit fiscal year
     * @param quarter      quarter number 1–4
     * @return {@link BudgetVarianceDTO} enriched with AI predictions and anomaly flags
     */
    @PostMapping("/variance/ai")
    public ResponseEntity<BudgetVarianceDTO> getVarianceWithAI(
            @RequestParam Long    costCenterId,
            @RequestParam Integer fiscalYear,
            @RequestParam Integer quarter) {

        log.info("AI variance request: costCenter={} Q{}/{}", costCenterId, quarter, fiscalYear);

        try {
            BudgetVarianceDTO result = varianceAnalysisService.computeVarianceWithPrediction(
                    costCenterId, fiscalYear, quarter);
            return ResponseEntity.ok(result);

        } catch (RestClientException ex) {
            // Degrade gracefully: return variance without AI predictions if Python service is down
            log.warn("AI service unavailable — returning variance-only response: {}", ex.getMessage());
            BudgetVarianceDTO fallback = varianceAnalysisService.computeVariance(
                    costCenterId, fiscalYear, quarter);
            return ResponseEntity.ok(fallback);
        }
    }
}
