package com.portfolio.controlling.service;

import com.portfolio.controlling.ai.AnomalyDetector;
import com.portfolio.controlling.ai.PredictionEngine;
import com.portfolio.controlling.model.dto.BudgetVarianceDTO;
import com.portfolio.controlling.model.dto.PredictionRequestDTO;
import com.portfolio.controlling.model.dto.PredictionResponseDTO;
import com.portfolio.controlling.model.entity.*;
import com.portfolio.controlling.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Core controlling service: orchestrates the Soll/Ist variance analysis workflow.
 *
 * <p>Responsibility chain:
 * <ol>
 *   <li>Load the approved budget (Soll) from {@link BudgetRepository}.</li>
 *   <li>Aggregate actual spend (Ist) from {@link TransactionRepository}.</li>
 *   <li>Compute absolute and relative variance.</li>
 *   <li>Delegate AI forecasting and anomaly detection to the Python microservice
 *       via {@link PredictionEngine} and {@link AnomalyDetector}.</li>
 *   <li>Persist {@link Prediction} and {@link Anomaly} entities.</li>
 *   <li>Assemble and return a {@link BudgetVarianceDTO} for the API layer.</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VarianceAnalysisService {

    private final BudgetRepository       budgetRepository;
    private final TransactionRepository  transactionRepository;
    private final CostCenterRepository   costCenterRepository;
    private final BudgetJpaRepository    predictionRepository;
    private final AnomalyRepository      anomalyRepository;
    private final PredictionEngine       predictionEngine;
    private final AnomalyDetector        anomalyDetector;

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Computes the variance for a cost centre / period without invoking the AI service.
     * Fast path used for dashboards that show Soll/Ist numbers without forecasts.
     *
     * @param costCenterId target cost centre
     * @param fiscalYear   four-digit year
     * @param quarter      1–4
     * @return populated variance DTO (predictions list will be empty)
     */
    public BudgetVarianceDTO computeVariance(Long costCenterId, int fiscalYear, int quarter) {
        Budget budget = loadBudget(costCenterId, fiscalYear, quarter);
        CostCenter costCenter = loadCostCenter(costCenterId);

        BigDecimal actualSpend = sumActualSpend(costCenterId, fiscalYear, quarter);
        return buildVarianceDTO(costCenter, budget, actualSpend, List.of());
    }

    /**
     * Full controlling workflow: variance calculation + AI prediction + anomaly detection.
     *
     * <p>This method calls the Python microservice synchronously.  If the AI service is
     * unavailable the exception propagates — callers should handle it and fall back to
     * {@link #computeVariance} for a degraded-mode response.
     *
     * @param costCenterId target cost centre
     * @param fiscalYear   four-digit year
     * @param quarter      1–4
     * @return variance DTO enriched with AI predictions and anomaly flags
     */
    @Transactional
    public BudgetVarianceDTO computeVarianceWithPrediction(
            Long costCenterId, int fiscalYear, int quarter) {

        Budget budget = loadBudget(costCenterId, fiscalYear, quarter);
        CostCenter costCenter = loadCostCenter(costCenterId);

        BigDecimal actualSpend = sumActualSpend(costCenterId, fiscalYear, quarter);

        // Collect historical transactions to give the model a training set
        List<Transaction> history = transactionRepository
                .findByCostCenterIdOrderByTransactionDateAsc(costCenterId);

        // Build the request payload for the Python microservice
        PredictionRequestDTO request = buildPredictionRequest(budget, history);

        // Step 1 — variance forecast
        PredictionResponseDTO response = predictionEngine.requestPrediction(request);
        persistPrediction(budget.getId(), response);

        // Step 2 — anomaly detection (re-uses the same historical data)
        List<PredictionResponseDTO.AnomalyDTO> anomalyDTOs =
                anomalyDetector.detectAnomalies(request);
        persistAnomalies(anomalyDTOs);

        log.debug("Variance analysis complete: costCenter={} Q{}/{} overrun={}",
                costCenterId, quarter, fiscalYear, response.getPredictedOverrun());

        return buildVarianceDTO(costCenter, budget, actualSpend, List.of(response));
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /** Loads the approved budget or throws if the period has no budget entry. */
    private Budget loadBudget(Long costCenterId, int fiscalYear, int quarter) {
        return budgetRepository
                .findByCostCenterIdAndFiscalYearAndQuarter(costCenterId, fiscalYear, quarter)
                .orElseThrow(() -> new NoSuchElementException(
                        "No budget for costCenter=%d year=%d Q%d".formatted(
                                costCenterId, fiscalYear, quarter)));
    }

    /** Loads the cost centre entity or throws if it does not exist. */
    private CostCenter loadCostCenter(Long costCenterId) {
        return costCenterRepository.findById(costCenterId)
                .orElseThrow(() -> new NoSuchElementException("CostCenter not found: " + costCenterId));
    }

    /**
     * Determines the date boundaries of a fiscal quarter and aggregates actual spend.
     *
     * <p>Quarter boundaries (ISO calendar):
     * <ul>
     *   <li>Q1: Jan 1 – Mar 31</li>
     *   <li>Q2: Apr 1 – Jun 30</li>
     *   <li>Q3: Jul 1 – Sep 30</li>
     *   <li>Q4: Oct 1 – Dec 31</li>
     * </ul>
     */
    private BigDecimal sumActualSpend(Long costCenterId, int fiscalYear, int quarter) {
        // First month of the quarter: Q1=1, Q2=4, Q3=7, Q4=10
        int startMonth = (quarter - 1) * 3 + 1;
        LocalDate from = LocalDate.of(fiscalYear, startMonth, 1);
        LocalDate to   = from.plusMonths(3).minusDays(1);

        return transactionRepository.sumAmountByCostCenterAndDateRange(costCenterId, from, to);
    }

    /**
     * Packages budget and historical transactions into the DTO the Python service expects.
     * Converts each {@link Transaction} into a lightweight data point carrying the amount
     * and the day-of-year index used as the regression feature.
     */
    private PredictionRequestDTO buildPredictionRequest(
            Budget budget, List<Transaction> history) {

        List<PredictionRequestDTO.TransactionDataPoint> dataPoints = history.stream()
                .map(tx -> PredictionRequestDTO.TransactionDataPoint.builder()
                        .amount(tx.getAmount())
                        .dayOfYear(tx.getTransactionDate().getDayOfYear())
                        .description(tx.getDescription())
                        .build())
                .toList();

        return PredictionRequestDTO.builder()
                .costCenterId(budget.getCostCenterId())
                .budgetId(budget.getId())
                .allocatedAmount(budget.getAllocatedAmount())
                .fiscalYear(budget.getFiscalYear())
                .quarter(budget.getQuarter())
                .historicalTransactions(dataPoints)
                .build();
    }

    /**
     * Persists the prediction returned by the AI service so historical forecasts
     * are retained for audit and trend analysis.
     */
    private void persistPrediction(Long budgetId, PredictionResponseDTO response) {
        Prediction prediction = Prediction.builder()
                .budgetId(budgetId)
                .predictedOverrun(response.getPredictedOverrun())
                .confidenceScore(response.getConfidenceScore())
                .calculatedAt(LocalDateTime.now())
                .build();
        predictionRepository.save(prediction);
    }

    /** Persists each flagged anomaly returned by the AI service. */
    private void persistAnomalies(List<PredictionResponseDTO.AnomalyDTO> anomalyDTOs) {
        List<Anomaly> entities = anomalyDTOs.stream()
                .map(dto -> Anomaly.builder()
                        .transactionId(dto.getTransactionId())
                        .severity(dto.getSeverity())
                        .reasonCode(dto.getReasonCode())
                        .build())
                .toList();
        anomalyRepository.saveAll(entities);
    }

    /**
     * Assembles the final {@link BudgetVarianceDTO} from its constituent parts.
     *
     * <p>Variance percentage is guarded against division-by-zero: if the allocated amount
     * is zero (no budget approved), the percentage is returned as zero rather than throwing.
     */
    private BudgetVarianceDTO buildVarianceDTO(
            CostCenter costCenter,
            Budget budget,
            BigDecimal actualSpend,
            List<PredictionResponseDTO> predictions) {

        BigDecimal variance = budget.getAllocatedAmount().subtract(actualSpend);

        BigDecimal variancePercent = BigDecimal.ZERO;
        if (budget.getAllocatedAmount().compareTo(BigDecimal.ZERO) != 0) {
            variancePercent = variance
                    .divide(budget.getAllocatedAmount(), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        return BudgetVarianceDTO.builder()
                .costCenterId(costCenter.getId())
                .costCenterName(costCenter.getName())
                .budgetId(budget.getId())
                .allocatedAmount(budget.getAllocatedAmount())
                .actualSpend(actualSpend)
                .variance(variance)
                .variancePercent(variancePercent)
                .fiscalYear(budget.getFiscalYear())
                .quarter(budget.getQuarter())
                .predictions(predictions)
                .build();
    }
}
