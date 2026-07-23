/**
 * app.js — Main application coordinator for the Forensic Anomaly Dashboard.
 *
 * This module is the single entry point loaded by index.html as a
 * `<script type="module">`.  Its only responsibilities are:
 *
 *   1. Wire DOM event listeners (Run Audit button, Enter-key shortcut).
 *   2. Delegate network I/O to the api module.
 *   3. Delegate chart rendering to the AuditChart class.
 *   4. Update the status banner with the forensic verdict and MAE.
 *
 * No business logic lives here — that follows the "smart model, dumb view"
 * principle: the page reflects state, it does not compute it.
 */

import { fetchAuditData } from "./api.js";
import { AuditChart }     from "./auditChart.js";

// ── DOM element references ────────────────────────────────────────────────────

const runAuditBtn    = document.getElementById("runAuditBtn");
const costCenterInput = document.getElementById("costCenterInput");
const statusBanner   = document.getElementById("statusBanner");
const statusIcon     = document.getElementById("statusIcon");
const statusLabel    = document.getElementById("statusLabel");
const statusMae      = document.getElementById("statusMae");
const chartOverlay   = document.getElementById("chartOverlay");

// ── Module-level chart instance ───────────────────────────────────────────────

// Instantiated once; render() is called on each audit run to update the chart
// with fresh data without recreating the DOM element.
const auditChart = new AuditChart("benfordChart");

// ── Event listeners ───────────────────────────────────────────────────────────

// Primary trigger: "Run Audit" button click
runAuditBtn.addEventListener("click", handleRunAudit);

// Convenience: pressing Enter in the input field triggers the audit so the
// user does not have to reach for the mouse after typing a cost centre ID.
costCenterInput.addEventListener("keydown", (event) => {
  if (event.key === "Enter") handleRunAudit();
});

// ── Core handler ─────────────────────────────────────────────────────────────

/**
 * Orchestrates a full audit cycle:
 *   1. Validates that a cost centre ID was entered.
 *   2. Puts the button into a loading state.
 *   3. Calls the API (or falls back to mock data).
 *   4. Hands the result to the chart and the status banner.
 *   5. Restores the button state regardless of outcome.
 */
async function handleRunAudit() {
  const costCenterId = costCenterInput.value.trim();

  // Guard: do not fire an API call for an empty input
  if (!costCenterId) {
    costCenterInput.focus();
    costCenterInput.classList.add("text-input--error");
    // Remove the error highlight after the next keystroke
    costCenterInput.addEventListener(
      "input",
      () => costCenterInput.classList.remove("text-input--error"),
      { once: true }
    );
    return;
  }

  // ── Loading state ─────────────────────────────────────────────────────────
  setButtonLoading(true);
  hideBanner();

  try {
    // Delegate all HTTP logic to the api module
    const auditData = await fetchAuditData(costCenterId);

    // ── Render chart ────────────────────────────────────────────────────────
    hideChartOverlay();
    auditChart.render(auditData);

    // ── Update status banner ────────────────────────────────────────────────
    renderBanner(auditData);

  } catch (unexpectedError) {
    // This branch is reached only if the api module itself throws — the
    // module already handles network failures internally via its mock fallback,
    // so this catches true programming errors (malformed JSON, etc.)
    console.error("[app] Unexpected error during audit:", unexpectedError);
    renderErrorBanner(unexpectedError.message);

  } finally {
    // Always restore the button so the user can trigger a new audit
    setButtonLoading(false);
  }
}

// ── DOM update helpers ────────────────────────────────────────────────────────

/**
 * Switches the Run Audit button between its normal and loading states.
 *
 * A spinner element is injected while loading so the user has immediate
 * visual feedback that a network call is in progress.
 *
 * @param {boolean} isLoading
 */
function setButtonLoading(isLoading) {
  runAuditBtn.disabled = isLoading;

  if (isLoading) {
    // Replace button text with a CSS spinner + label
    runAuditBtn.innerHTML =
      '<span class="spinner" aria-hidden="true"></span> Analysing…';
  } else {
    // Restore original label
    runAuditBtn.innerHTML = '<span aria-hidden="true">&#128269;</span> Run Audit';
  }
}

/**
 * Populates and reveals the status banner based on the audit verdict.
 *
 * Visual language:
 *   - ANOMALY DETECTED → red background (.alert-danger), warning icon
 *   - CLEAN            → green background (.alert-safe), checkmark icon
 *
 * The MAE is shown as a percentage on the right edge of the banner so that
 * analysts can immediately assess the magnitude of the deviation.
 *
 * @param {object} auditData - BenfordAnalysisResponse from the API
 */
function renderBanner(auditData) {
  const isAnomalous = auditData.is_anomalous;
  const mae         = auditData.mae;

  // Toggle semantic color class
  statusBanner.classList.remove("alert-danger", "alert-safe", "status-banner--hidden");
  statusBanner.classList.add(isAnomalous ? "alert-danger" : "alert-safe");

  // Icon: ⚠ for danger, ✓ for safe
  statusIcon.textContent  = isAnomalous ? "⚠" : "✓";

  // Label text
  statusLabel.textContent = isAnomalous
    ? "ANOMALY DETECTED — Benford's Law violation flagged"
    : "CLEAN — Distribution consistent with authentic data";

  // MAE metric: show as a percentage with two decimal places
  if (mae != null) {
    const maePercent = (mae * 100).toFixed(2);
    statusMae.textContent = `MAE: ${maePercent} %  (threshold 3.00 %)`;
  } else {
    // mae is null when the engine returned an insufficient-data error
    statusMae.textContent = auditData.error ?? "";
  }
}

/**
 * Shows a neutral danger banner for unexpected application errors (not
 * Benford-level anomalies — these are runtime/network failures).
 *
 * @param {string} message - Error message surfaced from the catch block
 */
function renderErrorBanner(message) {
  statusBanner.classList.remove("alert-safe", "status-banner--hidden");
  statusBanner.classList.add("alert-danger");

  statusIcon.textContent  = "✕";
  statusLabel.textContent = `Audit failed — ${message}`;
  statusMae.textContent   = "";
}

/**
 * Hides the status banner by restoring the hidden utility class.
 * Called at the start of each audit cycle to clear the previous result.
 */
function hideBanner() {
  statusBanner.classList.remove("alert-danger", "alert-safe");
  statusBanner.classList.add("status-banner--hidden");
}

/**
 * Removes the placeholder overlay that covers the chart canvas before the
 * first audit result arrives.  Called once after the first successful fetch.
 */
function hideChartOverlay() {
  chartOverlay.classList.add("chart-overlay--hidden");
}
