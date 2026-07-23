/**
 * api.js — HTTP client module for the Forensic Audit dashboard.
 *
 * Responsibility: all network I/O is isolated here so that app.js stays
 * free of fetch boilerplate and the mock can be swapped for a real
 * endpoint without touching any other module.
 *
 * Exported surface:
 *   fetchAuditData(costCenterId: string) → Promise<AuditResult>
 *
 * AuditResult shape (matches BenfordAnalysisResponse from the Java backend):
 * {
 *   cost_center_id:        string,
 *   is_anomalous:          boolean,
 *   mae:                   number | null,
 *   expected_distribution: { "1": number, …, "9": number },
 *   actual_distribution:   { "1": number, …, "9": number },
 *   error:                 string | null
 * }
 */

// ── Mock dataset ──────────────────────────────────────────────────────────────
//
// Simulates a response from an anomalous cost centre so the UI can be
// exercised before the Java backend's /api/audit/{id} route is wired up.
//
// The "actual" distribution was deliberately skewed to reflect what human-
// fabricated numbers look like: digit 1 is under-represented (~15% vs the
// natural 30.1%) and mid-range digits 3–5 are inflated, producing an MAE
// well above the 0.03 detection threshold.

const MOCK_ANOMALOUS_RESPONSE = {
  cost_center_id: "MOCK-CC-042",
  is_anomalous: true,
  mae: 0.0478,
  expected_distribution: {
    "1": 0.3010, "2": 0.1761, "3": 0.1249,
    "4": 0.0969, "5": 0.0792, "6": 0.0669,
    "7": 0.0580, "8": 0.0512, "9": 0.0458,
  },
  // Fabricated amounts cluster around 3–5, avoiding the naturally dominant 1
  actual_distribution: {
    "1": 0.1450, "2": 0.1380, "3": 0.1890,
    "4": 0.1620, "5": 0.1440, "6": 0.0740,
    "7": 0.0610, "8": 0.0500, "9": 0.0370,
  },
  error: null,
};

// A second mock simulates a clean (authentic) cost centre for contrast
const MOCK_CLEAN_RESPONSE = {
  cost_center_id: "MOCK-CC-001",
  is_anomalous: false,
  mae: 0.0182,
  expected_distribution: {
    "1": 0.3010, "2": 0.1761, "3": 0.1249,
    "4": 0.0969, "5": 0.0792, "6": 0.0669,
    "7": 0.0580, "8": 0.0512, "9": 0.0458,
  },
  // Closely follows Benford — minor natural sampling variation only
  actual_distribution: {
    "1": 0.2870, "2": 0.1810, "3": 0.1270,
    "4": 0.0940, "5": 0.0810, "6": 0.0650,
    "7": 0.0590, "8": 0.0530, "9": 0.0530,
  },
  error: null,
};

// ── Public API ────────────────────────────────────────────────────────────────

/**
 * Requests a Benford's Law forensic audit for the given cost centre.
 *
 * Calls the Java backend at `GET /api/audit/{costCenterId}`, which in turn
 * proxies to the Python FastAPI microservice's POST /detect-anomalies endpoint
 * and returns a BenfordAnalysisResponse JSON payload.
 *
 * If the backend is unreachable (network error, 5xx) the catch block activates
 * and returns a mock anomalous response so the dashboard remains interactive
 * during local development before the Java backend is fully wired.
 *
 * @param {string} costCenterId - Alphanumeric cost centre code (e.g. "CC-IT-042")
 * @returns {Promise<object>} Resolved with the audit result object
 */
export async function fetchAuditData(costCenterId) {
  // Encode the ID in case it contains slashes or special characters
  const url = `/api/audit/${encodeURIComponent(costCenterId)}`;

  try {
    const response = await fetch(url, {
      method: "GET",
      headers: {
        // Signal to the backend that we expect a JSON response
        Accept: "application/json",
      },
    });

    // Treat any non-2xx HTTP status as an error so the catch block activates
    if (!response.ok) {
      throw new Error(`Server responded with status ${response.status}`);
    }

    return await response.json();

  } catch (networkOrParseError) {
    // ── Mock fallback ───────────────────────────────────────────────────────
    //
    // The Java backend is not yet running (or has not wired up the audit
    // route), so return deterministic mock data to keep the UI functional.
    //
    // Alternate between the anomalous and clean mock based on the last
    // character of the cost centre ID: even → clean, odd/letter → anomalous.
    // This lets a developer quickly test both visual states.
    console.warn(
      "[api] Backend unavailable — falling back to mock data.",
      networkOrParseError.message
    );

    const lastChar = costCenterId.trim().slice(-1);
    const isEven   = /[02468]/.test(lastChar);

    // Shallow-clone the mock so the caller cannot mutate the module-level constant
    const mock = isEven ? MOCK_CLEAN_RESPONSE : MOCK_ANOMALOUS_RESPONSE;
    return { ...mock, cost_center_id: costCenterId };
  }
}
