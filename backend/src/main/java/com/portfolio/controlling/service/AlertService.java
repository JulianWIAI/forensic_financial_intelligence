package com.portfolio.controlling.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Notification service responsible for dispatching high-priority fraud alerts
 * when the Benford's Law forensic engine flags a cost centre as anomalous.
 *
 * <p><b>Portfolio note:</b> In this implementation the alert is simulated via
 * {@link org.slf4j.Logger} at {@code WARN} level.  The log line is deliberately
 * formatted to resemble a real CFO notification message so the alert content is
 * immediately visible in the application log during demonstrations.
 *
 * <p>In a production system, replace the {@code log.warn} call with:
 * <ul>
 *   <li>An SMTP client (Spring Mail / JavaMailSender) to send an email.</li>
 *   <li>A Slack Incoming Webhook POST via {@code RestTemplate}.</li>
 *   <li>A PagerDuty / OpsGenie event API call for on-call escalation.</li>
 *   <li>A JMS / Kafka message for async downstream processing.</li>
 * </ul>
 */
@Slf4j
@Service
public class AlertService {

    // ── Notification targets (would be injected from config in production) ────

    /** Mock CFO email address for the simulated notification. */
    private static final String CFO_EMAIL   = "cfo@portfolio-company.com";

    /** Mock Slack channel handle for the simulated ping. */
    private static final String CFO_SLACK   = "#finance-alerts @cfo";

    /** Benford's Law MAE detection threshold, mirroring the Python engine's constant. */
    private static final double MAE_THRESHOLD_PERCENT = 3.0;

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Fires a high-priority fraud alert for a cost centre whose transaction set
     * has been flagged as a Benford's Law violation.
     *
     * <p>The alert message is structured to contain:
     * <ol>
     *   <li>The affected cost centre identifier for immediate triage.</li>
     *   <li>The MAE as a percentage so the severity can be assessed at a glance.</li>
     *   <li>The detection threshold to contextualise the deviation.</li>
     *   <li>A plain-language interpretation referencing numeric steganography
     *       so a non-technical recipient (e.g. the CFO) understands the implication.</li>
     *   <li>A recommended immediate action (audit + transaction freeze).</li>
     * </ol>
     *
     * @param costCenterId      the cost centre whose ledger triggered the alert
     * @param meanAbsoluteError the MAE value returned by the Python forensic engine
     *                          (decimal, e.g. 0.0478 for 4.78 %)
     */
    public void triggerFraudAlert(String costCenterId, double meanAbsoluteError) {
        double maePercent = meanAbsoluteError * 100.0;

        // Build the notification body as a multi-line string so it renders cleanly
        // in log aggregation tools (Kibana, Splunk, CloudWatch Logs).
        String alertBody = """
                \n
                ╔══════════════════════════════════════════════════════════════╗
                ║          [URGENT ALARM] — FORENSIC INTEGRITY BREACH         ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  TO      : %s                   ║
                ║  CHANNEL : %-54s║
                ║  FROM    : PVA Forensic Intelligence Engine (Automated)     ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  SUBJECT : [CRITICAL] Steganographic Financial Manipulation  ║
                ║            Suspected in Cost Center %-25s║
                ╠══════════════════════════════════════════════════════════════╣
                ║                                                              ║
                ║  The transaction dataset for Cost Center [%s]       ║
                ║  exhibits signs of steganographic financial manipulation.    ║
                ║                                                              ║
                ║  Benford's Law deviation (MAE) : %5.2f %%                  ║
                ║  Detection threshold           :  %.2f %%                   ║
                ║                                                              ║
                ║  Human-fabricated numbers appear to have been injected       ║
                ║  into the operational ledger.  The leading-digit frequency   ║
                ║  distribution deviates significantly from the natural        ║
                ║  logarithmic baseline expected of authentic financial data.  ║
                ║                                                              ║
                ║  RECOMMENDED ACTION:                                         ║
                ║    1. Freeze all pending transactions for this cost center.  ║
                ║    2. Initiate a full forensic audit of recent postings.     ║
                ║    3. Notify Legal & Compliance immediately.                 ║
                ║                                                              ║
                ╚══════════════════════════════════════════════════════════════╝
                """
                .formatted(
                        CFO_EMAIL,
                        CFO_SLACK,
                        costCenterId,
                        costCenterId,
                        maePercent,
                        MAE_THRESHOLD_PERCENT
                );

        // WARN level ensures the alert appears in production log aggregators
        // configured with INFO as the default threshold.
        log.warn("[FRAUD ALERT]{}", alertBody);
    }
}
