/**
 * auditChart.js — Chart.js wrapper for the Benford's Law distribution visualisation.
 *
 * Encapsulates all Chart.js configuration so that app.js remains free of
 * charting concerns: it only calls render() and destroy().
 *
 * The "mixed chart" approach renders two overlapping datasets on a shared
 * set of axes:
 *
 *   Dataset 1 — Line (The Baseline):
 *     Benford's Law expected probabilities.  Rendered in blue/gray so it
 *     reads as a stable, authoritative reference curve.
 *
 *   Dataset 2 — Bar (The Audit):
 *     Observed leading-digit frequencies in the submitted ledger.  Color
 *     switches to red (anomalous) or green (clean) based on is_anomalous.
 *
 * X-axis: Digits 1–9
 * Y-axis: Probability as a percentage (0 %–40 %)
 *
 * Exported surface:
 *   class AuditChart
 *     constructor(canvasId: string)
 *     render(auditData: object): void
 *     destroy(): void
 */

// ── Color constants ──────────────────────────────────────────────────────────

// Benford's Law baseline line — steel blue, consistent with the corporate palette
const COLOR_BENFORD_LINE        = "rgb(59, 130, 246)";     // blue-500
const COLOR_BENFORD_LINE_FILL   = "rgba(59, 130, 246, 0.08)";
const COLOR_BENFORD_POINT       = "rgb(30, 64, 175)";      // blue-800 for dot contrast

// Bar colors driven by the anomaly verdict
const COLOR_BAR_ANOMALOUS       = "rgba(220, 38,  38,  0.75)"; // red-600
const COLOR_BAR_ANOMALOUS_HOVER = "rgba(220, 38,  38,  0.90)";
const COLOR_BAR_SAFE            = "rgba( 22, 163, 74,  0.75)"; // green-600
const COLOR_BAR_SAFE_HOVER      = "rgba( 22, 163, 74,  0.90)";

// ── Digit labels ─────────────────────────────────────────────────────────────

// Shared x-axis labels for both datasets — digits 1 through 9
const DIGIT_LABELS = ["1", "2", "3", "4", "5", "6", "7", "8", "9"];

// ── AuditChart class ─────────────────────────────────────────────────────────

export class AuditChart {
  /**
   * @param {string} canvasId - The `id` attribute of the <canvas> element to
   *   render into (e.g. "benfordChart").
   */
  constructor(canvasId) {
    this._canvasId    = canvasId;
    /** @type {Chart|null} Holds the active Chart.js instance; null before first render. */
    this._chartInstance = null;
  }

  // ── Public methods ──────────────────────────────────────────────────────────

  /**
   * Renders (or re-renders) the mixed Benford chart with the supplied audit data.
   *
   * If a chart instance already exists it is destroyed before a new one is
   * created — Chart.js does not support mutating the chart type after creation,
   * so a full rebuild is the safest update strategy.
   *
   * @param {object} auditData - BenfordAnalysisResponse from the API:
   *   {
   *     is_anomalous:          boolean,
   *     expected_distribution: { "1": number, …, "9": number },
   *     actual_distribution:   { "1": number, …, "9": number }
   *   }
   */
  render(auditData) {
    // Tear down the previous chart instance to release canvas and event handlers
    this.destroy();

    const canvas = document.getElementById(this._canvasId);
    if (!canvas) {
      console.error(`[AuditChart] Canvas element #${this._canvasId} not found.`);
      return;
    }

    const ctx = canvas.getContext("2d");

    // Convert the API's decimal probabilities (0–1) to percentages for the Y-axis
    const expectedValues = DIGIT_LABELS.map(
      (d) => this._toPercent(auditData.expected_distribution[d])
    );
    const actualValues = DIGIT_LABELS.map(
      (d) => this._toPercent(auditData.actual_distribution[d])
    );

    // Pick bar colors based on the forensic verdict
    const barColor      = auditData.is_anomalous ? COLOR_BAR_ANOMALOUS       : COLOR_BAR_SAFE;
    const barHoverColor = auditData.is_anomalous ? COLOR_BAR_ANOMALOUS_HOVER : COLOR_BAR_SAFE_HOVER;

    // ── Chart.js configuration ──────────────────────────────────────────────
    // `Chart` is the global constructor injected by the CDN script loaded in
    // index.html before this module executes.
    this._chartInstance = new Chart(ctx, {
      // The top-level type is "bar" — individual datasets can override it
      // via their own `type` property (this is the "mixed chart" pattern).
      type: "bar",

      data: {
        labels: DIGIT_LABELS,
        datasets: [
          // ── Dataset 1: Benford's Law expected curve (line) ──────────────
          {
            type:  "line",
            label: "Benford's Law (Expected)",
            data:  expectedValues,

            // Line appearance
            borderColor:     COLOR_BENFORD_LINE,
            borderWidth:     2.5,
            borderDash:      [],          // solid line for the authoritative baseline

            // Area fill below the line — very subtle so bars remain dominant
            fill:            true,
            backgroundColor: COLOR_BENFORD_LINE_FILL,

            // Data point markers
            pointBackgroundColor: COLOR_BENFORD_POINT,
            pointBorderColor:     "#fff",
            pointBorderWidth:     2,
            pointRadius:          5,
            pointHoverRadius:     7,

            // Smooth interpolation — tension 0.3 gives a gentle logarithmic feel
            tension: 0.3,

            // Draw the line on top of the bars (higher z-order)
            order: 1,
          },

          // ── Dataset 2: Actual leading-digit distribution (bars) ─────────
          {
            type:  "bar",
            label: auditData.is_anomalous
              ? "Actual Distribution (⚠ Anomalous)"
              : "Actual Distribution (✓ Clean)",
            data: actualValues,

            backgroundColor: barColor,
            hoverBackgroundColor: barHoverColor,

            // Thin border on each bar for crisp edges against the white card background
            borderColor:  barColor.replace("0.75", "1"),
            borderWidth:  1,
            borderRadius: 3,

            // Draw bars beneath the line
            order: 2,
          },
        ],
      },

      options: {
        // Respond to the canvas wrapper's fixed CSS height
        responsive:          true,
        maintainAspectRatio: false,

        interaction: {
          // Show tooltip when hovering anywhere in the column, not just on the bar
          mode:      "index",
          intersect: false,
        },

        plugins: {
          legend: {
            position: "top",
            align:    "start",
            labels: {
              font:       { family: "'Inter', sans-serif", size: 12 },
              padding:    20,
              usePointStyle: true,
              pointStyle: "circle",
            },
          },

          tooltip: {
            callbacks: {
              // Format tooltip values as percentages with two decimal places
              label: (ctx) =>
                ` ${ctx.dataset.label}: ${ctx.parsed.y.toFixed(2)} %`,
            },
          },
        },

        scales: {
          x: {
            title: {
              display: true,
              text:    "Leading Digit",
              font:    { family: "'Inter', sans-serif", size: 12, weight: "600" },
              color:   "#475569",
            },
            grid: { display: false },      // no vertical grid lines — cleaner look
            ticks: {
              font: { family: "'Inter', sans-serif", size: 13 },
            },
          },

          y: {
            title: {
              display: true,
              text:    "Probability (%)",
              font:    { family: "'Inter', sans-serif", size: 12, weight: "600" },
              color:   "#475569",
            },
            min:  0,
            max:  40,       // Benford's digit-1 peak is ~30.1 %; 40 % gives breathing room
            ticks: {
              // Render y-axis labels as "12 %" instead of bare numbers
              callback: (value) => `${value} %`,
              font:     { family: "'Inter', sans-serif", size: 12 },
            },
            grid: {
              color: "rgba(0, 0, 0, 0.05)",   // very subtle horizontal rules
            },
          },
        },
      },
    });
  }

  /**
   * Tears down the active Chart.js instance and releases canvas resources.
   * Safe to call when no chart exists (no-op).
   */
  destroy() {
    if (this._chartInstance) {
      this._chartInstance.destroy();
      this._chartInstance = null;
    }
  }

  // ── Private helpers ─────────────────────────────────────────────────────────

  /**
   * Converts a decimal probability (0–1) to a percentage, rounded to 4 dp.
   * Handles undefined/null values from a sparse distribution by returning 0.
   *
   * @param {number|undefined} decimalValue
   * @returns {number} percentage value between 0 and 100
   */
  _toPercent(decimalValue) {
    if (decimalValue == null || isNaN(decimalValue)) return 0;
    return parseFloat((decimalValue * 100).toFixed(4));
  }
}
