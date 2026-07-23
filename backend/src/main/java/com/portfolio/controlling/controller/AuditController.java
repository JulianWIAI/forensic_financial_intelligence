package com.portfolio.controlling.controller;

import com.portfolio.controlling.ai.AiServiceClient;
import com.portfolio.controlling.model.dto.AnomalyResponseDTO;
import com.portfolio.controlling.model.dto.TransactionDTO;
import com.portfolio.controlling.util.MockTransactionGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;

import java.util.List;

/**
 * REST controller that wires the Chart.js frontend dashboard to the Python
 * Benford's Law forensic engine.
 *
 * <p>Base path: {@code /api/audit}
 *
 * <p>The single endpoint ({@code GET /{id}}) is consumed by the JavaScript
 * module {@code js/api.js} in the static frontend.  It:
 * <ol>
 *   <li>Generates a representative mock transaction dataset (≥ 100 entries)
 *       since a fully populated production database may not be available
 *       during the portfolio demonstration.</li>
 *   <li>Delegates the Benford analysis to {@link AiServiceClient}.</li>
 *   <li>Returns the Python service's JSON response verbatim so the Chart.js
 *       dashboard can render both the expected and actual digit distributions
 *       without any additional transformation in the Java layer.</li>
 * </ol>
 *
 * <p><b>Clean vs. Manipulated dataset selection:</b><br>
 * The controller determines which mock dataset to serve based on the last
 * character of the cost centre ID:
 * <ul>
 *   <li>Ends in an <em>odd digit</em> (1, 3, 5, 7, 9) → <b>manipulated</b> dataset
 *       → dashboard turns <b>red</b>.</li>
 *   <li>Ends in an <em>even digit or letter</em> → <b>clean</b> dataset
 *       → dashboard turns <b>green</b>.</li>
 * </ul>
 * This rule is symmetric with the mock fallback in the frontend {@code js/api.js}
 * so both paths produce consistent visual results during offline testing.
 *
 * <p>Example test IDs:
 * <ul>
 *   <li>{@code CC-IT-042} → even last digit → green (clean)</li>
 *   <li>{@code CC-IT-041} → odd last digit  → red   (anomalous)</li>
 *   <li>{@code AUDIT-RED} → ends in letter  → green (use {@code AUDIT-RED1} for red)</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    /**
     * Number of mock transactions generated per request.
     * Must exceed 100 to satisfy the Python engine's minimum-sample-size guard.
     * 120 gives a 20 % safety margin over the threshold.
     */
    private static final int MOCK_TRANSACTION_COUNT = 120;

    private final AiServiceClient aiServiceClient;

    // ── Endpoint ──────────────────────────────────────────────────────────────

    /**
     * Runs a full Benford's Law forensic audit for the specified cost centre and
     * returns the assessment result to the Chart.js dashboard.
     *
     * <pre>GET /api/audit/{id}</pre>
     *
     * @param id cost centre identifier supplied by the frontend input field
     * @return 200 with {@link AnomalyResponseDTO} on success;
     *         503 Service Unavailable if the Python AI microservice is unreachable
     */
    @GetMapping("/{id}")
    public ResponseEntity<AnomalyResponseDTO> getAuditResult(@PathVariable String id) {
        log.info("[AuditController] Audit request — costCenter={}", id);

        // ── Choose dataset mode ────────────────────────────────────────────────
        boolean useManipulated = isManipulatedTestId(id);

        List<TransactionDTO> transactions = useManipulated
                ? MockTransactionGenerator.generateManipulatedDataset(id, MOCK_TRANSACTION_COUNT)
                : MockTransactionGenerator.generateCleanDataset(id, MOCK_TRANSACTION_COUNT);

        log.debug("[AuditController] Prepared {} {} mock transactions for costCenter={}",
                MOCK_TRANSACTION_COUNT,
                useManipulated ? "MANIPULATED (Benford-violating)" : "CLEAN (Benford-conformant)",
                id);

        // ── Call Python AI microservice ────────────────────────────────────────
        try {
            AnomalyResponseDTO result = aiServiceClient.analyzeCostCenter(id, transactions);

            log.info("[AuditController] Audit complete — costCenter={} isAnomalous={} mae={}",
                    id, result.getIsAnomalous(), result.getMae());

            // Return the Python response directly — the JSON structure already matches
            // what BenfordAnalysisResponse in Chart.js expects (no transformation needed)
            return ResponseEntity.ok(result);

        } catch (RestClientException ex) {
            // The Python microservice is not running or returned a non-2xx error.
            // Return 503 so the frontend fetch() lands in its catch block and
            // falls back to the local mock data defined in js/api.js.
            log.warn("[AuditController] AI service unavailable for costCenter={}: {}",
                    id, ex.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Determines whether a cost centre ID should receive a Benford-violating
     * (manipulated) mock dataset.
     *
     * <p>Rule: if the last character of the ID is an odd digit (1, 3, 5, 7, 9)
     * the controller returns a manipulated dataset that will cause the dashboard
     * to display "ANOMALY DETECTED" in red.  Any other trailing character (even
     * digit or letter) results in a clean, Benford-conformant dataset.
     *
     * <p>This rule is intentionally symmetric with the mock-fallback logic in
     * {@code static/js/api.js} so the UI behaves consistently whether the Java
     * backend is running or not — important during iterative frontend development.
     *
     * @param costCenterId the raw ID string from the URL path variable
     * @return {@code true} if a manipulated dataset should be used
     */
    private boolean isManipulatedTestId(String costCenterId) {
        if (costCenterId == null || costCenterId.isEmpty()) {
            return false;
        }
        char lastChar = costCenterId.charAt(costCenterId.length() - 1);
        // Character arithmetic: '1'-'0'=1, '3'-'0'=3, etc. — odd → manipulated
        return Character.isDigit(lastChar) && ((lastChar - '0') % 2 != 0);
    }
}
