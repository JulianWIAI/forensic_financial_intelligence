package com.portfolio.controlling.util;

import com.portfolio.controlling.model.dto.TransactionDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Utility class that generates synthetic transaction datasets for testing and
 * development purposes when the production database is not yet populated.
 *
 * <p>Two generation modes are provided, each producing statistically distinct
 * leading-digit distributions:
 *
 * <ul>
 *   <li><b>Clean (Benford-conformant):</b> amounts drawn from a log-uniform
 *       distribution spanning three orders of magnitude (100–100 000).  This
 *       distribution inherently follows Benford's Law because the probability of
 *       any leading digit {@code d} in a log-uniform sample equals
 *       {@code log10(1 + 1/d)} — the same formula the forensic engine uses as
 *       its reference.  The generated MAE will typically be ≤ 0.02 (below the
 *       3 % detection threshold), so the dashboard turns green.</li>
 *
 *   <li><b>Manipulated (Benford-violating):</b> amounts drawn uniformly from the
 *       3 000–6 999 range.  This concentrates leading digits 3, 4, 5, and 6 at
 *       roughly 25 % each — far above their natural Benford frequencies (12.5 %,
 *       9.7 %, 7.9 %, 6.7 %).  The result is a MAE well above 0.03, so the
 *       dashboard turns red.  This mimics the statistical fingerprint left by a
 *       human who invents amounts that "feel random" to the human mind but cluster
 *       around psychologically comfortable mid-range values.</li>
 * </ul>
 *
 * <p>All amounts are seeded with a deterministic value derived from the cost centre
 * ID, so successive calls with the same ID return identical datasets — important
 * for reproducible audit logs and UI regression tests.
 */
public final class MockTransactionGenerator {

    // Prevent instantiation — all methods are static utilities
    private MockTransactionGenerator() {}

    // ── Booking description pools ─────────────────────────────────────────────

    /** Realistic ERP booking texts used in the clean (authentic) dataset. */
    private static final String[] DESCRIPTIONS_CLEAN = {
        "AWS Cloud Infrastructure Invoice",
        "Microsoft 365 License Renewal",
        "Office Supplies — Monthly Replenishment",
        "External Consulting Services",
        "Travel & Accommodation — Q3 Conference",
        "Hardware Procurement — Workstation Refresh",
        "SaaS Platform Maintenance Contract",
        "Marketing Campaign — Digital Channels",
        "Facility Management Services",
        "Legal Advisory Retainer",
    };

    /**
     * Booking texts that appear in a manipulated dataset.
     * Intentionally vaguer than the clean set — a common pattern in fraudulent ledgers
     * where fictitious transactions receive generic descriptions to avoid scrutiny.
     */
    private static final String[] DESCRIPTIONS_MANIPULATED = {
        "Vendor Payment Batch",
        "Expense Reimbursement — Pending Review",
        "Service Agreement Settlement",
        "Quarterly Clearing Entry",
        "Internal Cost Allocation Transfer",
    };

    // ── Public factory methods ────────────────────────────────────────────────

    /**
     * Generates a Benford-conformant transaction dataset.
     *
     * <p>Amounts are sampled from a log-uniform distribution:
     * <pre>
     *   amount = 10^(2 + U(0,1) × 3)   →   range [100, 100 000]
     * </pre>
     * The log-uniform law is mathematically equivalent to Benford's Law, so the
     * generated dataset passes forensic inspection with a low MAE.
     *
     * @param costCenterId used as the RNG seed for reproducibility
     * @param count        number of transactions to generate (must be ≥ 100 for the
     *                     Python engine to perform a valid Benford analysis)
     * @return immutable list of {@link TransactionDTO}s
     */
    public static List<TransactionDTO> generateCleanDataset(
            String costCenterId, int count) {

        // Seed offset +1 distinguishes clean from manipulated when the same ID is used
        Random random = new Random((long) costCenterId.hashCode() + 1L);
        List<TransactionDTO> result = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            // Log-uniform: exponent uniformly distributed → mantissa follows Benford
            double exponent = 2.0 + random.nextDouble() * 3.0;  // 2 to 5
            double amount   = Math.pow(10.0, exponent);
            amount = Math.round(amount * 100.0) / 100.0;         // round to 2 decimal places

            result.add(TransactionDTO.builder()
                    .id(costCenterId + "-TX-" + (i + 1))
                    .amount(amount)
                    .description(DESCRIPTIONS_CLEAN[i % DESCRIPTIONS_CLEAN.length])
                    .build());
        }

        return result;
    }

    /**
     * Generates a Benford-violating (manipulated) transaction dataset.
     *
     * <p>Amounts are sampled uniformly from the range [3 000, 6 999]:
     * <pre>
     *   amount = 3000 + U(0,1) × 4000
     * </pre>
     * This concentrates leading digits 3, 4, 5, 6 at ≈ 25 % each, compared to
     * their Benford expectations of 12.5 %, 9.7 %, 7.9 %, 6.7 %.  The resulting
     * MAE exceeds the 0.03 threshold, triggering the fraud alert pipeline.
     *
     * <p>This distribution simulates the behaviour of a fraudster who picks
     * "round-ish" amounts that feel believable in isolation but statistically
     * deviate from how natural business spending is distributed.
     *
     * @param costCenterId used as the RNG seed for reproducibility
     * @param count        number of transactions to generate
     * @return immutable list of {@link TransactionDTO}s
     */
    public static List<TransactionDTO> generateManipulatedDataset(
            String costCenterId, int count) {

        // Seed offset +2 ensures different sequence from the clean generator
        Random random = new Random((long) costCenterId.hashCode() + 2L);
        List<TransactionDTO> result = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            // Uniform 3 000–6 999: leading digits 3, 4, 5, 6 each get ~25%
            double amount = 3_000.0 + random.nextDouble() * 4_000.0;
            amount = Math.round(amount * 100.0) / 100.0;

            result.add(TransactionDTO.builder()
                    .id(costCenterId + "-TX-" + (i + 1))
                    .amount(amount)
                    .description(DESCRIPTIONS_MANIPULATED[i % DESCRIPTIONS_MANIPULATED.length])
                    .build());
        }

        return result;
    }
}
