"""
anomaly_detector.py — Forensic Anomaly Engine based on Benford's Law.

Forensic accounting context:
    Naturally occurring financial datasets obey Benford's Law: the leading digit
    of any amount drawn from a wide-ranging real-world distribution follows a
    logarithmic probability curve (P(d) = log10(1 + 1/d)).

    This engine cracks the "camouflage" of manipulated financial data by measuring
    how far a cost centre's leading-digit distribution deviates from this natural
    logarithmic baseline.  Human-fabricated numbers cluster around psychologically
    comfortable digits (5, 6, 7) and avoid edge digits (1, 8, 9), producing a
    Mean Absolute Error that exceeds the threshold observed in authentic ledgers.
"""

import numpy as np
import pandas as pd
from typing import Optional


# ── Constants ─────────────────────────────────────────────────────────────────

# Minimum transaction count required for the chi-square-style comparison to be
# statistically meaningful.  Below this threshold the digit frequencies are too
# sparse to distinguish genuine deviation from sampling noise.
MINIMUM_TRANSACTIONS: int = 100

# MAE threshold above which the dataset is flagged as a Benford anomaly.
# Empirical forensic accounting research places the boundary at ~0.03 (3%):
# authentic ledgers rarely exceed it; fabricated datasets almost always do.
MAE_THRESHOLD: float = 0.03


# ── Engine ────────────────────────────────────────────────────────────────────

class ForensicAnomalyEngine:
    """
    Implements Benford's Law analysis to expose numeric steganography in
    financial transaction datasets.

    This engine cracks the "camouflage" of manipulated financial data by
    identifying deviations from the natural logarithmic number distribution
    that authentic operational ledgers inherently follow.  Fraudsters who
    invent transactions tend to choose amounts whose leading digits feel
    "random" to a human mind — but that intuition systematically overweights
    mid-range digits and underweights digit 1, creating a statistical
    fingerprint that this engine is designed to detect.

    Usage:
        engine = ForensicAnomalyEngine()
        result = engine.analyze_cost_center(df)
    """

    def __init__(self) -> None:
        """
        Precomputes the Benford's Law expected probability for each leading digit
        (1 through 9) using the closed-form logarithmic formula:

            P(d) = log10(1 + 1/d)

        These reference probabilities are constant across all datasets and are
        stored once at construction time so they are not recalculated per request.
        The resulting distribution assigns ~30% probability to digit 1 and
        decreases monotonically to ~4.6% for digit 9 — the "fingerprint" of
        naturally generated numeric data spanning multiple orders of magnitude.
        """
        # Keys are the digit integers 1–9; values are their Benford probabilities.
        self.benford_expected: dict[int, float] = {
            digit: float(np.log10(1.0 + 1.0 / digit))
            for digit in range(1, 10)
        }

    # ── Public helpers ────────────────────────────────────────────────────────

    def extract_leading_digit(self, amount: float) -> Optional[int]:
        """
        Isolates the first significant (non-zero) digit from a monetary amount.

        This method cracks the "camouflage" created by sign conventions and
        decimal representations: a credit note of -0.0075 has a leading digit
        of 7, which must be extracted correctly for the distribution to reflect
        the true numeric signal rather than artefacts of accounting notation.

        Strategy:
          1. Take the absolute value to discard the sign (Benford analysis is
             sign-agnostic — a debit of 1 250 and a credit of -1 250 both
             contribute digit 1 to the distribution).
          2. Stringify and strip the decimal separator so that 0.0075 → "00075".
          3. Left-strip zeroes to arrive at the first significant character.

        Args:
            amount: Raw transaction amount (may be negative or fractional).

        Returns:
            Integer in range [1, 9], or None if the amount is zero or
            non-numeric (these rows are silently dropped before aggregation).
        """
        # Convert to absolute value and stringify; remove the decimal point so
        # fractional amounts like 0.075 yield "0075" rather than "0.075".
        raw = str(abs(amount)).replace(".", "").replace(",", "")

        # Strip leading zeros to find the first significant digit.
        significant = raw.lstrip("0")

        if not significant:
            # Amount is effectively zero — no valid leading digit.
            return None

        return int(significant[0])

    # ── Core analysis ─────────────────────────────────────────────────────────

    def analyze_cost_center(self, df_transactions: pd.DataFrame) -> dict:
        """
        Applies Benford's Law to the transaction amounts of a cost centre and
        returns a forensic assessment of whether the dataset appears authentic.

        This method cracks the "camouflage" of manipulated financial data by
        comparing the observed leading-digit frequency distribution against the
        natural logarithmic baseline.  The Mean Absolute Error (MAE) between
        the two distributions quantifies how far the dataset strays from what
        organically generated numbers look like — an elevated MAE is the
        statistical fingerprint of human number invention.

        Algorithm:
          1. Guard: reject datasets below the minimum sample size (statistical
             significance cannot be established with sparse digit frequencies).
          2. Map each transaction amount to its leading digit via
             :meth:`extract_leading_digit`.
          3. Compute the empirical frequency of each digit 1–9 in the dataset.
          4. Compute MAE = mean(|actual[d] - expected[d]|) for d in 1..9.
          5. Flag the dataset as anomalous if MAE > MAE_THRESHOLD (0.03).

        Args:
            df_transactions: DataFrame with at minimum an ``amount`` column
                             containing float transaction values.

        Returns:
            Dictionary with the following keys:

            ``is_anomalous`` (bool):
                True if the MAE exceeds 0.03, indicating potential fabrication.

            ``mae`` (float | None):
                Mean Absolute Error between actual and expected distributions.
                None when the minimum sample size is not met.

            ``expected_distribution`` (dict[str, float]):
                Benford's reference probabilities keyed by digit string ("1"–"9").

            ``actual_distribution`` (dict[str, float]):
                Observed frequencies in this dataset keyed by digit string ("1"–"9").

            ``error`` (str | None):
                Human-readable explanation when the analysis could not be completed.
        """
        # ── Guard: minimum sample size ────────────────────────────────────────

        n = len(df_transactions)
        if n < MINIMUM_TRANSACTIONS:
            return {
                "is_anomalous":          False,
                "mae":                   None,
                "expected_distribution": self._serialisable_expected(),
                "actual_distribution":   {},
                "error": (
                    f"Insufficient data: {n} transaction(s) submitted. "
                    f"Benford analysis requires a minimum of {MINIMUM_TRANSACTIONS} "
                    f"transactions to achieve statistical significance."
                ),
            }

        # ── Extract leading digits ─────────────────────────────────────────────

        # Apply the extractor row-by-row; dropna() silently discards zero-amount rows.
        leading_digits: pd.Series = (
            df_transactions["amount"]
            .apply(self.extract_leading_digit)
            .dropna()
            .astype(int)
        )

        total_valid = len(leading_digits)

        # ── Actual distribution ────────────────────────────────────────────────

        # Count occurrences of each digit and normalise to a probability.
        # Digits absent from the dataset get frequency 0 (authentic ledgers
        # should have at least some representation of every digit 1–9).
        digit_counts: pd.Series = leading_digits.value_counts()

        actual_distribution: dict[int, float] = {
            digit: float(digit_counts.get(digit, 0)) / total_valid
            for digit in range(1, 10)
        }

        # ── MAE calculation ────────────────────────────────────────────────────

        mae = float(
            np.mean([
                abs(actual_distribution[d] - self.benford_expected[d])
                for d in range(1, 10)
            ])
        )

        # ── Flag decision ──────────────────────────────────────────────────────

        is_anomalous: bool = mae > MAE_THRESHOLD

        return {
            "is_anomalous":          is_anomalous,
            "mae":                   round(mae, 6),
            "expected_distribution": self._serialisable_expected(),
            "actual_distribution": {
                str(d): round(actual_distribution[d], 6) for d in range(1, 10)
            },
            "error": None,
        }

    # ── Private helpers ───────────────────────────────────────────────────────

    def _serialisable_expected(self) -> dict[str, float]:
        """
        Returns the Benford expected distribution with string keys so the dict
        is directly JSON-serialisable (JSON does not support integer keys).
        """
        return {str(d): round(p, 6) for d, p in self.benford_expected.items()}
