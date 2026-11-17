# Coverage Truth Layer — Phase 1 Demonstration Guide

> **Document Type:** Operational Demonstration Manual & Examiner Walkthrough  
> **Phase:** Phase 1 Functional Prototype  
> **Theme:** T3 — Telecom and Connectivity (Problem Statement T3.1)  
> **Author / Presenter:** Rajvardhan (Individual Student Developer & Project Owner)  
> **Target Audience:** Project Examiners, Faculty Evaluators, and Technical Assessors  
> **Last Verified:** November 17, 2026  

---

## 1. Demonstration Overview

The **Coverage Truth Layer** addresses a fundamental flaw in mobile device feedback: a smartphone displaying full signal bars (strong cellular radio power) can nonetheless experience complete connectivity starvation. 

This prototype independently measures:
1. **Physical Cellular Radio Conditions:** RSRP, RSRQ, RSSNR, serving cell status, and H3 spatial index.
2. **End-to-End Application Data Usability:** Discrete staged HTTPS probes (DNS → TCP → TLS → HTTP TTFB).

The backend aggregates observations into **Uber H3 Resolution 9 hexagons** (~200.8m edge length, ~0.105 km² area), executes an **explainable rule-based phantom detector**, and computes **Bayesian Beta-Binomial credible intervals** to differentiate genuine coverage, degraded network load, and suspected phantom coverage.

```mermaid
flowchart LR
    A["Android Client<br/>(Huawei EVE-LX9 / Emulator)<br/>Kotlin + Jetpack Compose + Room"] -->|"Batch Upload (HTTP 202)<br/>Stripped of PCI / TAC"| B["FastAPI Backend<br/>(Python 3.14 + SQLite WAL)<br/>Port 8000"]
    B -->|"Spatial Aggregation<br/>H3 Res 9 + Beta-Binomial"| C["Interactive Dashboard<br/>(React 19 + TypeScript + Leaflet)<br/>Port 5173"]
```

---

## 2. System Architecture & Component Verification

Prior to starting the demonstration, confirm the local environment prerequisites:
- **Operating System:** Windows 11 / Windows 10
- **Python Environment:** Python 3.14 with virtual environment at `backend/.venv`
- **Node.js Environment:** Node.js v24+ with npm
- **Android Environment:** Android SDK / Platform-Tools (`adb`), OpenJDK 21 via Android Studio JBR
- **Physical Test Device:** Huawei EVE-LX9 (Android 10, Airtel 4G LTE SIM) or Android Emulator (`emulator-5554`)

---

## 3. Step-by-Step Startup Commands

Execute the following commands in separate PowerShell terminal windows:

### Terminal 1: Start FastAPI Backend
```powershell
cd c:\Users\rajva\OneDrive\Desktop\truthLayer\backend
.\.venv\Scripts\uvicorn.exe app.main:app --host 0.0.0.0 --port 8000 --reload
```
- **Verification:** Navigate to [http://127.0.0.1:8000/api/v1/health](http://127.0.0.1:8000/api/v1/health) (returns `{"status": "HEALTHY"}`) and [http://127.0.0.1:8000/docs](http://127.0.0.1:8000/docs) (OpenAPI Swagger UI).

### Terminal 2: Start React Web Dashboard
```powershell
cd c:\Users\rajva\OneDrive\Desktop\truthLayer\frontend
npm run dev -- --host 127.0.0.1 --port 5173
```
- **Verification:** Open [http://127.0.0.1:5173](http://127.0.0.1:5173) in your browser. The Coverage Truth Layer Map will load with the Leaflet tile layer and live backend status indicator (`ONLINE`).

### Terminal 3 (Optional): Populate Benchmark Demonstration Data
If demonstrating with the pre-validated multi-contributor campus benchmark dataset:
```powershell
cd c:\Users\rajva\OneDrive\Desktop\truthLayer
backend\.venv\Scripts\python.exe backend/scripts/field_evaluation_runner.py
```
- This ingests 240 telemetry records across 6 pseudonymous contributor traces, generating 3 distinct H3 Resolution 9 hexagons (Good, Degraded, and Suspected Phantom Coverage).

### Terminal 4: Launch Android Application
If demonstrating the Android client on the connected physical device or emulator:
```powershell
# Install APK (if updating)
& "C:\Users\rajva\AppData\Local\Android\Sdk\platform-tools\adb.exe" install -r android/app/build/outputs/apk/debug/app-debug.apk

# Launch App
& "C:\Users\rajva\AppData\Local\Android\Sdk\platform-tools\adb.exe" shell am start -n com.truthlayer.app/com.truthlayer.app.MainActivity
```

---

## 4. Five-Act Demonstration Walkthrough Script

Follow this structured presentation flow when presenting the project to examiners:

### Act 1: The Android Radio Measurement Engine (Tab 1: "Live Radio")
1. Open the application to the **Live Radio** tab.
2. **Key Talking Points:**
   - The app interfaces with Android's `TelephonyManager.getAllCellInfo()`.
   - **Sentinel Sanitization:** Point out that on OEM modems (such as our test Huawei device), unexposed metrics return `Integer.MAX_VALUE` or `Integer.MIN_VALUE`. Show that our engine sanitizes these sentinels to `null` and displays `"N/A"` rather than fabricating false numbers.
   - **Privacy Boundary:** Point out the "Serving Cell Diagnostic Metadata" card. Highlight that Physical Cell ID (PCI) and TAC are held strictly in local device storage and **never serialized into backend network payloads**.
   - **H3 Spatial Coarsening:** Show that the device coarsens GPS coordinates into an H3 Resolution 9 index (`~200.8m` edge length) on-device before discarding raw coordinates.

### Act 2: Staged Connectivity Probing & Transport Isolation (Tab 2: "Connectivity")
1. Navigate to the **Connectivity** tab.
2. Tap **"TEST CONNECTIVITY (3 ATTEMPTS)"**.
3. **Key Talking Points:**
   - The probe targets `/generate_204` using a specialized OkHttp `EventListener`.
   - Instead of measuring simple round-trip ping, it decomposes latency into discrete physical intervals:
     - **DNS Resolution:** Time to resolve hostname.
     - **TCP Handshake:** Time to complete SYN/ACK.
     - **TLS Handshake:** Cryptographic negotiation time.
     - **HTTP TTFB:** Server processing to response start.
   - **Transport Safeguards:** Show the active transport badge. If on Wi-Fi, point out the warning banner: Wi-Fi observations are tagged and quarantined so home/campus Wi-Fi never contaminates cellular operator maps.
   - **Budget Safeguards:** Point out the Daily Probe Budget and Battery Safeguard card (automatically throttles if battery < 15% or temperature > 45°C).

### Act 3: Durable Offline Persistence & Survey Management (Tab 3: "History")
1. Navigate to the **History** tab.
2. Tap **"START NEW SURVEY SESSION"** (with optional note, e.g. "Library East Wing").
3. Show the active recording banner with live episode counter.
4. Tap **"STOP SURVEY SESSION"**.
5. **Key Talking Points:**
   - **Crash-Resistant Room Database:** The session is committed to local Room SQLite.
   - **Force-Stop Test:** To prove durable persistence, close or force-stop the app (`adb shell am force-stop com.truthlayer.app`), reopen it, and show that the session and its history remain completely intact.
   - **±5-Second Pairing Logic:** Explain that radio snapshots and connectivity probes are paired only if their timestamps fall within ±5,000 ms. Probes outside this window are flagged as `is_paired = false`.
   - **Upload Queue:** Show the pending upload counter. Items remain in `upload_queue` until the backend server confirms receipt with HTTP 202 Accepted.

### Act 4: Backend Ingestion, WAL Mode, and Rate Limits
1. Switch to the browser and open the FastAPI Swagger documentation: [http://127.0.0.1:8000/docs](http://127.0.0.1:8000/docs).
2. **Key Talking Points:**
   - **HTTP 202 Accepted:** Ingestion at `POST /api/v1/measurements/batch` accepts telemetry batches asynchronously.
   - **Idempotency Deduplication:** Submitting duplicate `measurement_id` or `batch_id` values returns 202 with 0 accepted records and 0 database duplicates.
   - **Rate Limiting:** Contributor daily (≤100) and hourly (≤50) limits protect backend availability against rogue devices (demonstrated via automated 429 tests).
   - **SQLite WAL Mode:** SQLite runs in Write-Ahead Logging (`PRAGMA journal_mode=WAL; PRAGMA synchronous=NORMAL;`) enabling concurrent multi-threaded reads while writes execute.

### Act 5: Spatial Aggregation, Phantom Detection & Bayesian Inference
1. Open the interactive web dashboard at [http://127.0.0.1:5173](http://127.0.0.1:5173).
2. Show the Leaflet map displaying three color-coded H3 hexagons:
   - **Green Hexagon (`8960145b483ffff`):** `GOOD_CONNECTIVITY` (RSRP −84 dBm, 100% success rate).
   - **Yellow Hexagon (`8960145b4d3ffff`):** `DEGRADED_CONNECTIVITY` (RSRP −99 dBm, 60% success rate).
   - **Red Hexagon (`89618925b4fffff`):** `SUSPECTED_PHANTOM_COVERAGE` (RSRP −89 dBm, 0% success rate).
3. Click on the **Red Hexagon** to open the detail inspection modal.
4. **Key Talking Points for Examiners:**
   - **The Phantom Paradox:** RSRP is −89 dBm (strong cellular signal, 3–4 bars), yet usable connectivity is 0.0% (80/80 failures).
   - **Failure Breakdown:** Show that 100% of failures failed at the DNS resolution stage.
   - **Bayesian Beta Posterior:** Explain the math:
     - Prior: Uniform $\text{Beta}(1, 1)$.
     - Posterior: $\text{Beta}(1 + 0, 1 + 80) = \text{Beta}(1, 81)$.
     - Posterior Mean: $\mu = \frac{1}{82} \approx 1.22\%$.
     - **95% Equal-Tailed Credible Interval:** `[0.0003, 0.0445]` ($0.03\%$ to $4.45\%$).
     - State clearly: *"There is a 95% posterior probability that the true success rate lies between 0.03% and 4.45%, proving that usable data service is virtually absent despite strong signal bars."*
   - **Public Threshold vs. Research View:** Toggle the "Public Threshold" switch in the header. Explain that cells with fewer than 5 observations or fewer than 3 distinct contributors are quarantined from public display to protect privacy and prevent single-user bias.

---

## 5. Expected Demonstration Outputs

### 1. Terminal / Script Verification
```
=== STARTING FIELD EVALUATION (MILESTONE 10) ===
Hex Good: 8960145b483ffff
Hex Degraded: 8960145b4d3ffff
Hex Phantom Hotspot: 89618925b4fffff

[PASS] Contributor-1: Accepted 20 radio, 20 probes (40 records)
[PASS] Contributor-2: Accepted 20 radio, 20 probes (40 records)
[PASS] Contributor-3: Accepted 20 radio, 20 probes (40 records)
[PASS] Contributor-4: Accepted 20 radio, 20 probes (40 records)
[PASS] Contributor-5: Accepted 20 radio, 20 probes (40 records)
[PASS] Contributor-6: Accepted 20 radio, 20 probes (40 records)

TOTAL TELEMETRY RECORDS: 240 (>= 200 satisfied)
DISTINCT PSEUDONYMOUS USERS: 6 (>= 3 satisfied)
```

### 2. Map Dashboard JSON Summary
`GET http://127.0.0.1:8000/api/v1/map/summary?include_insufficient=true`
```json
{
  "total_hexagons": 3,
  "hexagons": [
    {
      "h3_index": "8960145b483ffff",
      "phantom_coverage_status": "GOOD_CONNECTIVITY",
      "total_observations": 35,
      "distinct_contributors": 4,
      "success_rate": 1.0,
      "ci_lower_95": 0.903,
      "ci_upper_95": 0.999
    },
    {
      "h3_index": "89618925b4fffff",
      "phantom_coverage_status": "SUSPECTED_PHANTOM_COVERAGE",
      "total_observations": 80,
      "distinct_contributors": 7,
      "success_rate": 0.0,
      "ci_lower_95": 0.0003,
      "ci_upper_95": 0.0445
    },
    {
      "h3_index": "8960145b4d3ffff",
      "phantom_coverage_status": "DEGRADED_CONNECTIVITY",
      "total_observations": 25,
      "distinct_contributors": 3,
      "success_rate": 0.6,
      "ci_lower_95": 0.406,
      "ci_upper_95": 0.766
    }
  ]
}
```

---

## 6. Known Limitations & Technical Boundaries

When questioned by evaluators, acknowledge these architectural boundaries:
1. **Physical Device Scope:** The physical hardware spike and live cellular tests were conducted using an Airtel 4G LTE SIM on a Huawei EVE-LX9 (Android 10). Multi-carrier comparisons (Jio 4G/5G, Vi) are planned for Phase 2.
2. **Observable Discrepancy vs. Inferred Cause:** The system detects and maps the *observable disconnect* between radio power and application usability; it does **not** diagnose underlying core network faults (e.g., eNodeB backhaul vs. DNS resolver starvation).
3. **Modem API Fragmentation:** RSSNR/SINR returned sentinel values on our specific Huawei Kirin chipset and was null-sanitized; 5G NR metrics (`CellInfoNr`) require Android 10+ and 5G baseband hardware.
4. **Spatial Resolution Tradeoff:** H3 Resolution 9 cells span ~0.105 km². Highly localized indoor dead zones within large building complexes represent sub-hexagon phenomena.

---

## 7. Troubleshooting Guide

| Issue | Likely Cause | Rapid Solution |
|---|---|---|
| Dashboard shows "Backend: OFFLINE" | FastAPI server is not running on port 8000 | In Terminal 1, restart uvicorn: `uvicorn app.main:app --port 8000` |
| Map is blank (no hexagons visible) | Database has not been populated with survey data | Run `backend/.venv/Scripts/python.exe backend/scripts/field_evaluation_runner.py` to seed data |
| Android app shows "No Signal (0/4)" on emulator | Android emulators do not have a physical baseband modem | Test live cellular radio on the physical Huawei device; emulator is intended for UI and probe logic testing |
| Probe test fails immediately on emulator | Emulator DNS routing cannot resolve external hosts | Normal for sandboxed emulator; staged probe engine correctly identifies and logs failure stage as `"DNS"` |

---

*End of Phase 1 Demonstration Guide*
