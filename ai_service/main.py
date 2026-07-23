"""
main.py — FastAPI entry point for the PVA AI Microservice.

Exposes endpoints consumed by the Java Spring Boot backend:
    POST /predict-variance   → year-end budget overrun forecast (regression)
    POST /detect-anomalies   → forensic Benford's Law analysis of a cost centre's transactions
    GET  /health             → liveness probe
"""

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field
from typing import Optional
import pandas as pd
import logging

from models.variance_predictor import VariancePredictor
from models.anomaly_detector import ForensicAnomalyEngine

# ── Logging ───────────────────────────────────────────────────────────────────

logging.basicConfig(level=logging.INFO, format="%(asctime)s | %(levelname)s | %(message)s")
logger = logging.getLogger(__name__)

# ── FastAPI app ───────────────────────────────────────────────────────────────

app = FastAPI(
    title="PVA AI Microservice",
    description="Predictive Variance Analysis — ML endpoints for the Spring Boot backend",
    version="1.0.0",
)

# ── Model singletons (loaded once on startup, not per request) ────────────────

# Regression model for /predict-variance
variance_predictor = VariancePredictor()

# Forensic Benford's Law engine for /detect-anomalies
forensic_engine = ForensicAnomalyEngine()


# ── Schemas: /predict-variance (unchanged) ────────────────────────────────────

class TransactionDataPoint(BaseModel):
    """Single historical expenditure record forwarded from the Java backend."""
    amount:      float          = Field(..., description="Transaction amount in base currency")
    day_of_year: int            = Field(..., ge=1, le=366, description="Day-of-year index (1–366)")
    description: Optional[str] = Field(None, description="Free-text booking description")


class PredictionRequest(BaseModel):
    """Payload sent by PredictionEngine.java to /predict-variance."""
    cost_center_id:          int
    budget_id:               int
    allocated_amount:        float = Field(..., gt=0)
    fiscal_year:             int
    quarter:                 int   = Field(..., ge=1, le=4)
    historical_transactions: list[TransactionDataPoint] = Field(default_factory=list)


class AnomalyFlag(BaseModel):
    """Single anomalous transaction entry embedded in PredictionResponse."""
    transaction_id: int
    severity:       str  # LOW | MEDIUM | HIGH | CRITICAL
    reason_code:    str  # AMOUNT_SPIKE | UNUSUAL_DATE | STATISTICAL_OUTLIER
    explanation:    str


class PredictionResponse(BaseModel):
    """Variance forecast returned by /predict-variance."""
    predicted_overrun: float = Field(..., description="Projected overrun in base currency (negative = surplus)")
    confidence_score:  float = Field(..., ge=0.0, le=1.0)
    anomalies:         list[AnomalyFlag] = Field(default_factory=list)


# ── Schemas: /detect-anomalies (forensic Benford engine) ─────────────────────

class Transaction(BaseModel):
    """
    A single ledger entry submitted for forensic Benford's Law analysis.

    The ``id`` field is a string to accommodate ERP systems that use
    alphanumeric document numbers (e.g. "INV-2025-00341").
    """
    id:          str
    amount:      float
    description: str


class AnomalyRequest(BaseModel):
    """
    Payload sent to ``POST /detect-anomalies``.

    Groups a batch of transactions under the cost centre they belong to so the
    engine can perform the Benford analysis at the correct organisational level.
    ``cost_center_id`` is a string to match the broader ERP data model where
    cost centre codes are alphanumeric (e.g. "CC-IT-042").
    """
    cost_center_id: str
    transactions:   list[Transaction]


class BenfordAnalysisResponse(BaseModel):
    """
    Forensic Benford's Law assessment returned by ``POST /detect-anomalies``.

    Summarises whether the submitted transaction set deviates from the natural
    logarithmic digit distribution, providing both the scalar MAE metric and
    the full per-digit breakdown for audit trail purposes.
    """
    cost_center_id:       str

    # True when MAE > 0.03 — the dataset likely contains fabricated numbers
    is_anomalous:         bool

    # Mean Absolute Error between actual and Benford's expected distribution.
    # None indicates the minimum sample size was not met.
    mae:                  Optional[float]

    # Benford's Law reference probabilities (digits "1"–"9")
    expected_distribution: dict[str, float]

    # Observed frequencies in the submitted dataset (digits "1"–"9")
    actual_distribution:   dict[str, float]

    # Human-readable explanation when the analysis could not be completed
    error:                Optional[str] = None


# ── Endpoint: /predict-variance ───────────────────────────────────────────────

@app.post(
    "/predict-variance",
    response_model=PredictionResponse,
    summary="Predict year-end budget variance",
    description=(
        "Trains a linear regression on the submitted historical transaction series "
        "and extrapolates projected year-end total spend. Returns the predicted overrun "
        "relative to the approved budget (allocatedAmount)."
    ),
)
def predict_variance(request: PredictionRequest) -> PredictionResponse:
    """
    Controlling workflow — budget overrun forecast.

    The Java backend submits the full historical transaction series and the
    approved budget.  The model extrapolates year-end spend and computes:
        predicted_overrun = projected_year_end_spend - allocated_amount
    """
    logger.info(
        "predict-variance: costCenter=%d budget=%d txCount=%d",
        request.cost_center_id,
        request.budget_id,
        len(request.historical_transactions),
    )

    if len(request.historical_transactions) < 2:
        # Too few data points for a reliable regression extrapolation
        raise HTTPException(
            status_code=422,
            detail="At least 2 historical transactions are required for variance prediction.",
        )

    predicted_overrun, confidence_score = variance_predictor.predict(
        transactions=request.historical_transactions,
        allocated_amount=request.allocated_amount,
        fiscal_year=request.fiscal_year,
    )

    return PredictionResponse(
        predicted_overrun=round(predicted_overrun, 2),
        confidence_score=round(confidence_score, 4),
        anomalies=[],  # anomalies are a separate concern handled by /detect-anomalies
    )


# ── Endpoint: /detect-anomalies ───────────────────────────────────────────────

@app.post(
    "/detect-anomalies",
    response_model=BenfordAnalysisResponse,
    summary="Forensic Benford's Law analysis",
    description=(
        "Applies Benford's Law to a cost centre's transaction amounts to detect "
        "numeric steganography — instances where human-fabricated numbers attempt "
        "to blend into natural operational ledgers.  A Mean Absolute Error above "
        "0.03 (3%) between the observed and expected leading-digit distributions "
        "flags the dataset as potentially containing manipulated figures."
    ),
)
def detect_anomalies(request: AnomalyRequest) -> BenfordAnalysisResponse:
    """
    Forensic accounting workflow — Benford's Law digit-distribution analysis.

    Converts the incoming transaction list into a Pandas DataFrame, feeds it
    to the ForensicAnomalyEngine, and wraps the result with the cost_center_id
    for downstream audit logging by the Java backend.
    """
    logger.info(
        "detect-anomalies (Benford): costCenter=%s txCount=%d",
        request.cost_center_id,
        len(request.transactions),
    )

    # Convert Pydantic models to a DataFrame so the engine can use pandas operations.
    # Only the ``amount`` column is required by the engine; id and description are
    # carried along for potential future row-level reporting.
    df = pd.DataFrame([
        {"id": tx.id, "amount": tx.amount, "description": tx.description}
        for tx in request.transactions
    ])

    # Delegate the Benford analysis to the forensic engine
    result: dict = forensic_engine.analyze_cost_center(df)

    logger.info(
        "Benford result: costCenter=%s isAnomalous=%s mae=%s",
        request.cost_center_id,
        result.get("is_anomalous"),
        result.get("mae"),
    )

    return BenfordAnalysisResponse(
        cost_center_id=request.cost_center_id,
        **result,
    )


# ── Health check ──────────────────────────────────────────────────────────────

@app.get("/health", summary="Service health probe")
def health() -> dict:
    """Liveness probe consumed by Docker / K8s readiness checks."""
    return {"status": "ok", "service": "pva-ai-microservice"}
