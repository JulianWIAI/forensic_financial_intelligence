package com.portfolio.controlling.repository;

import com.portfolio.controlling.model.entity.Anomaly;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link Anomaly} entities.
 *
 * <p>Anomaly records are created by {@link com.portfolio.controlling.ai.AnomalyDetector}
 * whenever the Python microservice flags one or more transactions in a cost centre's
 * spend history as statistically unusual.
 */
@Repository
public interface AnomalyRepository extends JpaRepository<Anomaly, Long> {

    /**
     * Returns all anomalies linked to a specific transaction.
     * A single transaction may receive multiple anomaly records if it triggers
     * more than one detection rule (e.g. AMOUNT_SPIKE + DUPLICATE_SUSPICION).
     */
    List<Anomaly> findByTransactionId(Long transactionId);

    /**
     * Returns all anomalies with a given severity level across all transactions.
     * Used by the alerting service to prioritise follow-up actions for HIGH / CRITICAL findings.
     */
    List<Anomaly> findBySeverity(String severity);
}
