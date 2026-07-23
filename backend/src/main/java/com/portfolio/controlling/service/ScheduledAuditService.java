package com.portfolio.controlling.service;

import com.portfolio.controlling.ai.AiServiceClient;
import com.portfolio.controlling.model.dto.AnomalyResponseDTO;
import com.portfolio.controlling.model.dto.TransactionDTO;
import com.portfolio.controlling.model.entity.CostCenter;
import com.portfolio.controlling.model.entity.Transaction;
import com.portfolio.controlling.repository.CostCenterRepository;
import com.portfolio.controlling.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

import java.util.List;

/**
 * Scheduled "tripwire" service that sweeps every active cost centre nightly
 * and triggers a fraud alert if any ledger fails the Benford's Law test.
 *
 * <p>Execution schedule:
 * <ul>
 *   <li><b>Production:</b> {@code cron = "0 0 2 * * ?"} — fires every day at 02:00 AM
 *       when transaction volumes are low and the audit does not compete with
 *       real-time ERP traffic.</li>
 *   <li><b>Development / testing:</b> swap to {@code fixedRate = 30_000} (30 s) to
 *       verify the pipeline without waiting for 2 AM.  Remember to revert before
 *       committing.</li>
 * </ul>
 *
 * <p>Responsibility chain:
 * <ol>
 *   <li>Load all {@link CostCenter} entities from the repository.</li>
 *   <li>For each, fetch its ordered transaction history.</li>
 *   <li>Skip cost centres with fewer than 100 transactions (engine threshold).</li>
 *   <li>Map {@link Transaction} entities to {@link TransactionDTO}s and call
 *       {@link AiServiceClient#analyzeCostCenter}.</li>
 *   <li>If {@code is_anomalous == true}, invoke {@link AlertService#triggerFraudAlert}.</li>
 *   <li>Log a summary upon completion regardless of individual errors.</li>
 * </ol>
 *
 * <p>Individual cost-centre failures are caught and logged rather than aborting the
 * entire sweep — a single unreachable AI service call should not prevent the
 * remaining cost centres from being audited.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduledAuditService {

    /** Minimum number of transactions required by the Python Benford engine. */
    private static final int MINIMUM_TRANSACTION_COUNT = 100;

    private final AiServiceClient       aiServiceClient;
    private final AlertService          alertService;
    private final CostCenterRepository  costCenterRepository;
    private final TransactionRepository transactionRepository;

    // ── Scheduled entry point ─────────────────────────────────────────────────

    /**
     * Nightly Benford's Law audit sweep.
     *
     * <p>Annotated with {@code @Transactional(readOnly = true)} so all repository
     * calls within the sweep share a single read-only database transaction.
     * This prevents N+1 connection pool contention when iterating over many
     * cost centres in one sweep.
     *
     * <p>To run faster during local testing, replace the {@code cron} with:
     * <pre>@Scheduled(fixedRate = 30_000)</pre>
     */
    @Scheduled(cron = "0 0 2 * * ?")   // Every day at 02:00 AM
    // @Scheduled(fixedRate = 30_000)   // ← Uncomment for 30-second dev loop
    @Transactional(readOnly = true)
    public void runNightlyBenfordAudit() {
        log.info("[ScheduledAudit] ═══ Nightly Benford's Law sweep starting ═══");

        List<CostCenter> costCenters = costCenterRepository.findAll();

        if (costCenters.isEmpty()) {
            // Normal during initial setup before any cost centre data is seeded
            log.info("[ScheduledAudit] No cost centres found in database — sweep aborted.");
            return;
        }

        log.info("[ScheduledAudit] Auditing {} cost centre(s)…", costCenters.size());

        int audited = 0;
        int skipped = 0;
        int flagged = 0;
        int errors  = 0;

        for (CostCenter costCenter : costCenters) {
            String ccId = String.valueOf(costCenter.getId());

            try {
                List<Transaction> transactions = transactionRepository
                        .findByCostCenterIdOrderByTransactionDateAsc(costCenter.getId());

                if (transactions.size() < MINIMUM_TRANSACTION_COUNT) {
                    // The Python engine requires 100+ rows for a statistically valid MAE
                    log.debug("[ScheduledAudit] Skipping {} ({}) — only {} transaction(s), "
                                    + "minimum is {}.",
                            costCenter.getName(), ccId,
                            transactions.size(), MINIMUM_TRANSACTION_COUNT);
                    skipped++;
                    continue;
                }

                // Map JPA entities to the lightweight DTO the HTTP client expects
                List<TransactionDTO> dtos = mapToDTO(transactions);

                AnomalyResponseDTO result = aiServiceClient.analyzeCostCenter(ccId, dtos);
                audited++;

                if (Boolean.TRUE.equals(result.getIsAnomalous())) {
                    flagged++;
                    // Mae may be null if the engine returned an error body — default to 0.0
                    double mae = result.getMae() != null ? result.getMae() : 0.0;
                    alertService.triggerFraudAlert(ccId, mae);
                } else {
                    log.debug("[ScheduledAudit] {} ({}) — CLEAN (MAE={}).",
                            costCenter.getName(), ccId, result.getMae());
                }

            } catch (RestClientException ex) {
                // AI service is unreachable — log and continue to the next cost centre
                log.error("[ScheduledAudit] AI service call failed for {} ({}): {}",
                        costCenter.getName(), ccId, ex.getMessage());
                errors++;
            } catch (Exception ex) {
                // Catch-all to ensure one bad cost centre never aborts the sweep
                log.error("[ScheduledAudit] Unexpected error for {} ({}): {}",
                        costCenter.getName(), ccId, ex.getMessage(), ex);
                errors++;
            }
        }

        log.info("[ScheduledAudit] ═══ Sweep complete — "
                        + "audited={} flagged={} skipped={} errors={} ═══",
                audited, flagged, skipped, errors);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Converts a list of {@link Transaction} JPA entities to {@link TransactionDTO}s
     * for the AI service HTTP client.
     *
     * <p>The entity {@code id} (Long) is stringified so it is compatible with the
     * Python service's string-typed {@code id} field.
     * The entity {@code amount} (BigDecimal) is converted to {@code Double} — precision
     * is sufficient because the Benford engine only inspects the leading digit.
     */
    private List<TransactionDTO> mapToDTO(List<Transaction> transactions) {
        return transactions.stream()
                .map(tx -> TransactionDTO.builder()
                        .id(String.valueOf(tx.getId()))
                        .amount(tx.getAmount().doubleValue())
                        .description(tx.getDescription() != null ? tx.getDescription() : "")
                        .build())
                .toList();
    }
}
