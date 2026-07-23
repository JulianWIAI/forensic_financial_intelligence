"""
variance_predictor.py — Scikit-learn linear regression model for budget overrun prediction.

Business logic (Controlling):
    Given a time-series of actual expenditures (Ist-Buchungen) and the approved budget (Soll),
    extrapolate the cumulative spend to fiscal year-end (day 365) and compute:

        predicted_overrun = projected_year_end_spend - allocated_amount

    A positive value means the cost centre is expected to overrun its budget.
    A negative value signals a projected underspend (surplus).
"""

import numpy as np
from sklearn.linear_model import LinearRegression
from sklearn.metrics import r2_score
from typing import TYPE_CHECKING

if TYPE_CHECKING:
    # Avoid circular import; the dataclass lives in main.py at runtime
    from main import TransactionDataPoint


class VariancePredictor:
    """
    Lightweight linear regression wrapper for year-end spend extrapolation.

    Design decision: uses sklearn's LinearRegression (OLS) rather than a more
    complex model because:
      a) Controlling datasets are small (dozens to a few hundred transactions per quarter).
      b) The linear trend assumption is well-understood by finance stakeholders.
      c) The model is retrained fresh per request so there is no stale-model risk.
    """

    def predict(
        self,
        transactions: list,           # list[TransactionDataPoint] from main.py
        allocated_amount: float,
        fiscal_year: int,
    ) -> tuple[float, float]:
        """
        Trains a regression model on the historical transaction series and
        extrapolates projected cumulative spend to day 365 of the fiscal year.

        Args:
            transactions:     Ordered list of TransactionDataPoint objects.
            allocated_amount: Approved budget for the period (Soll).
            fiscal_year:      Target year (used to check whether the year has ended).

        Returns:
            (predicted_overrun, confidence_score) tuple.
            predicted_overrun: projected_spend_at_year_end - allocated_amount
            confidence_score:  R² of the fitted regression (clamped to [0, 1])
        """
        # ── Build feature matrix and target vector ────────────────────────────

        # X: day-of-year index (the single regression feature)
        # y: cumulative spend up to that day (gives the model the spending trajectory)
        days    = np.array([tx.day_of_year for tx in transactions], dtype=float)
        amounts = np.array([tx.amount      for tx in transactions], dtype=float)

        # Compute running cumulative sum so the model learns the growth curve
        cumulative_spend = np.cumsum(amounts)

        X = days.reshape(-1, 1)         # sklearn requires 2-D feature array
        y = cumulative_spend

        # ── Fit OLS regression ────────────────────────────────────────────────

        model = LinearRegression()
        model.fit(X, y)

        # ── Extrapolate to year-end (day 365) ─────────────────────────────────

        year_end_day = np.array([[365]])
        projected_year_end_spend = float(model.predict(year_end_day)[0])

        # ── Compute confidence (R²) ───────────────────────────────────────────

        y_pred = model.predict(X)
        r2 = r2_score(y, y_pred)

        # Clamp R² to [0, 1]: negative R² (worse than mean baseline) is treated as 0
        confidence_score = float(max(0.0, min(1.0, r2)))

        # ── Derive overrun ────────────────────────────────────────────────────

        predicted_overrun = projected_year_end_spend - allocated_amount

        return predicted_overrun, confidence_score
