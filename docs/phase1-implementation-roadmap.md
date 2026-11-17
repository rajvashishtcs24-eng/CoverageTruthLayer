# Coverage Truth Layer — Phase 1 Implementation Roadmap

> **Document Status:** Completed & Fully Verified Implementation Reference  
> **Version:** 1.2  
> **Date:** 2026-11-17  
> **Author / Maintainer:** Solo Developer & Project Owner (Individual Student Mini-Project)  
> **Status:** All Milestones (M0–M10) Successfully Implemented, Tested, Documented, and Verified.

---

## Milestone Completion & Verification Status

| Milestone | Title / Focus | Status | Verification Evidence |
|---|---|---|---|
| **M0** | Technical Feasibility Spike | **COMPLETED** | Verified on Huawei EVE-LX9 (Android 10, Airtel 40445); `docs/m0-feasibility-report.md` signed off. |
| **M1** | Project Foundations & API Contracts | **COMPLETED** | Android (`android/`), FastAPI (`backend/`), and React (`frontend/`) scaffolding built and verified (`cb54b9f`). |
| **M2** | Android Radio Measurement Engine | **COMPLETED** | Sentinel sanitization, nullable RSSNR, `LiveNetworkScreen`, unit tests passing (`ff74f48`). |
| **M3** | Android Staged Connectivity Probe Engine | **COMPLETED** | Discrete stage timing (DNS/TCP/TLS/TTFB), transport validator, battery/data safeguards, on-device probe verified (`6af2bc4`). |
| **M4** | Local Storage & Offline Synchronisation | **COMPLETED** | Room DB v2, ±5s `PairingEngine`, `UploadQueueDao`, `HistoryScreen`, process-death persistence verified (`9103e5a`). |
| **M5** | Backend Ingestion & Storage Integration | **COMPLETED** | FastAPI `/measurements/batch` returning 202 Accepted, SQLite WAL mode, rate limits & idempotency verified (`c32dfe2`). |
| **M6** | Validation & Geographic Aggregation | **COMPLETED** | `ValidationService`, audit logging via `validation_event`, H3 Res 9 aggregation verified (`f5231f2`). |
| **M7** | Rule-Based Phantom Coverage Detector | **COMPLETED** | Explainable 7-state detector, structured `rules_evaluated` and evidence JSON verified (`7f9f62f`). |
| **M8** | Statistical Confidence Engine | **COMPLETED** | Bayesian Beta posterior & 95% Credible Intervals via `scipy.stats.beta`, publication threshold filter verified (`7f9f62f`). |
| **M9** | Interactive Geographic Coverage Web Map | **COMPLETED** | React 19 + Leaflet + H3-js map, 5-tier status colors, inspection modal, production build verified (`6b9a2e0`). |
| **M10** | Campus Field Evaluation & Report | **COMPLETED** | 240 accepted records across 6 contributors, confirmed phantom coverage hotspot, `docs/field-evaluation-report.md` signed off. |

---

## Overview

This roadmap breaks Phase 1 implementation into 11 milestones (M0 through M10) tailored specifically for an **individual student developer**.

To ensure success as a solo project, development proceeds **strictly sequentially with clear dependencies**. This deliberately avoids the context-switching fatigue, coordination overhead, and premature integration churn that arises from attempting to build multiple subsystems in parallel.

### The Four-Stage Milestone Verification Cycle

Every milestone follows a disciplined four-stage cycle:
1. **Implementation:** Build the designated component cleanly within its workstream.
2. **Testing:** Write automated unit/integration tests and execute physical device checks.
3. **Documentation:** Keep schemas, contracts, and markdown logs synchronized with the code.
4. **Verification & Sign-Off:** Confirm all acceptance criteria pass before advancing to the next milestone.

### Sequential Critical Path

```
M0 (Technical Feasibility Spike)
  │
  ▼
M1 (Project Foundations & API Contracts)
  │
  ▼
M2 (Android Radio Measurement Service)
  │
  ▼
M3 (Android Staged Connectivity Probe Engine)
  │
  ▼
M4 (Android Local Storage & Offline Queue)
  │
  ▼
M5 (Backend Ingestion & Storage)
  │
  ▼
M6 (Validation & Geographic Aggregation Pipeline)
  │
  ▼
M7 (Rule-Based Phantom-Coverage Detection Engine)
  │
  ▼
M8 (Statistical Confidence & Beta-Binomial Credible Intervals)
  │
  ▼
M9 (Interactive Geographic Coverage Web Map)
  │
  ▼
M10 (Campus Field Evaluation & Empirical Findings Report)
```

---

## Milestone 0 — Technical Feasibility Spike

**Objective:** Empirically verify Android TelephonyManager and connectivity probing behaviour on the physical test device before committing to full application development. Document every metric that is available, unavailable, or returning sentinel values. Validate that our architectural assumptions hold in practice.

**Components Involved:**
- Standalone spike Android app (`spike/m0-feasibility/`) — completely decoupled from the production app
- TelephonyManager `CellInfo` reading (`CellInfoLte`, `CellInfoNr`) and sentinel filtering
- Staged HTTPS connectivity probe with timing via OkHttp `EventListener`
- `FusedLocationProviderClient` acquisition time and accuracy
- Room database read/write roundtrip
- Device battery, temperature, and power-save status detection
- `docs/m0-feasibility-report.md` template

**Dependencies:** None — this is the mandatory starting milestone.

**Estimated Duration:** 2–3 days

**Expected Deliverable:**
- A functional, runnable minimal Android application in `spike/m0-feasibility/`
- Completed `docs/m0-feasibility-report.md` with real device findings committed to the repository

**Acceptance Criteria:**
- [ ] Spike app runs on the physical Android test smartphone without crashing
- [ ] `allCellInfo` is retrieved and parsed; LTE RSRP, RSRQ, and RSSNR (SINR proxy) are inspected and classified
- [ ] Staged HTTPS probe accurately measures DNS, TCP, TLS, and HTTP response latencies
- [ ] Location fix obtained with accuracy ≤ 50m using `PRIORITY_BALANCED_POWER_ACCURACY`
- [ ] Room database writes and reads a benchmark record in < 50ms
- [ ] Battery level, charging state, and system power-save mode are accurately detected
- [ ] A 15-minute active measurement test is run and battery drain is recorded in `m0-feasibility-report.md`
- [ ] Any unsupported or sentinel metric is identified and documented; architectural rules are updated accordingly
- [ ] Solo developer signs off on `docs/m0-feasibility-report.md` before authorizing M1

**Testing Approach:**
- Must be executed on a physical Android smartphone with an active SIM card and cellular data. (Do not rely on the Android emulator for radio baseband metrics).
- Test under varied radio conditions: strong WiFi, cellular data, and simulated network loss (airplane mode).
- Review Logcat output to catch any hidden `SecurityException` or platform rate-limiting.

**Developer Milestone Workflow:**
- **Implement:** Complete spike code in `spike/m0-feasibility/`.
- **Test:** Run on physical test device under WiFi and 4G/LTE mobile data.
- **Document:** Record observations into `docs/m0-feasibility-report.md`.
- **Verify:** Confirm whether LTE RSRP/RSRQ/RSSNR are valid numbers or sentinels before proceeding.

---

## Milestone 1 — Project Foundations and API Contracts

**Objective:** Establish all project scaffolding, finalize API contracts, and agree on shared development conventions. All three systems (Android, Backend, Frontend) must compile and run a clean "Hello World" before any feature work begins, preventing integration mismatches later.

**Components Involved:**
- Android: Empty Compose app, Hilt DI setup, Room dependency added, Retrofit stub
- Backend: Empty FastAPI app, router stubs for all endpoints, Pydantic model skeletons
- Frontend: Vite + TypeScript React app, Leaflet map stub rendering a world map
- Shared: `.env.example` files, UUID/H3 version pinning decisions, GitHub Actions lint CI

**Dependencies:** Milestone 0 (Feasibility Spike verified)

**Estimated Duration:** 3–4 days

**Expected Deliverable:** Three separate "Hello World" applications that compile and run. API contract documents committed to `docs/`. GitHub Actions runs linting on push.

**Acceptance Criteria:**
- [ ] Android app compiles and runs on emulator/device; shows a Compose "Hello TruthLayer" screen
- [ ] FastAPI app starts and serves `GET /api/v1/health` → `{"status": "healthy"}`
- [ ] React app runs on `localhost:5173` and renders a Leaflet map (no data yet)
- [ ] `docs/api-contract.md` verified and aligned with Pydantic request/response models
- [ ] `.env.example` files present for Android and backend projects
- [ ] GitHub Actions lint workflow passes on `main` branch
- [ ] Documented version pins: H3 resolution (9), H3 libraries (Android: h3-java, Python: h3-py, JS: h3-js), UUID strategy (client-generated v4)
- [ ] `CONTRIBUTING.md` with commit conventions and workflow notes

**Testing Approach:** Smoke test only — verify each app starts without crashes. Scaffolding unit test suites (JUnit 5 for Android, pytest for backend, Vitest for React) are set up.

**Developer Milestone Workflow:**
- **Implement:** Initialize git repos/modules, set up build scripts and directory structures.
- **Test:** Run Android app, start Uvicorn FastAPI server, launch Vite dev server.
- **Document:** Commit finalized API contract to `docs/api-contract.md`.
- **Verify:** Ensure all 3 scaffolding apps build and run cleanly without dependency conflicts.

---

## Milestone 2 — Android Radio Measurement

**Objective:** Implement TelephonyManager-based radio measurement collection. The app must reliably capture signal metrics (RSRP, RSRQ, network type, operator) without fabricating values when metrics are unavailable.

**Components Involved:**
- `RadioMeasurementService` — Android foreground service with persistent notification
- `TelephonyCallback` (API 31+) / `PhoneStateListener` (legacy fallback for API < 31)
- `CellInfo` parsing: `CellInfoLte`, `CellInfoNr`, `CellInfoGsm`, `CellInfoWcdma`
- `RadioMeasurement` data class (Kotlin)
- `RadioMeasurementViewModel` for UI display
- Foreground notification channel setup

**Dependencies:** Milestone 1

**Estimated Duration:** 5–6 days

**Expected Deliverable:** Android app displays live signal metrics on screen. All unavailable values shown as "N/A". Foreground notification visible during active measurement.

**Acceptance Criteria:**
- [ ] App correctly displays RSRP, RSRQ, RSSI, SINR (where available), network type, and operator MCC+MNC
- [ ] Values returned as `Integer.MAX_VALUE` or `Integer.MIN_VALUE` by Android API are sanitized to `null` and displayed as "N/A" — not stored or uploaded
- [ ] 5G NR metrics (NR RSRP, NR RSRQ, NR SINR) parsed from `CellInfoNr` where available; `null` otherwise
- [ ] `RadioMeasurementService` runs as a foreground service with a persistent notification
- [ ] Foreground notification shows current signal strength and measurement count
- [ ] Service continues collecting measurements when app is backgrounded
- [ ] `READ_PHONE_STATE` and `ACCESS_FINE_LOCATION` permissions requested and checked at runtime
- [ ] Unit tests pass for CellInfo parsing with mocked return values covering: normal LTE, unavailable RSRQ, 5G NR anchored, HSPA fallback

**Testing Approach:**
- Unit tests for `CellInfo` parsing logic using mocked `CellInfoLte` and `CellInfoNr` objects with known and boundary values (including `Integer.MAX_VALUE` sentinel). Run on JVM with JUnit 5.
- Manual testing on the physical Android test device (emulators cannot reliably simulate `CellInfo`). Document which metrics are available on the device in `docs/device-compatibility.md`.
- Test foreground service persistence: minimize app → verify notification remains → check measurements continue.
- Test permission denial handling: deny `READ_PHONE_STATE` → app shows graceful error, no crash.

**Developer Milestone Workflow:**
- **Implement:** Build `RadioMeasurementService`, `TelephonyCallback` listener, and Compose metric display screen.
- **Test:** Run JVM unit tests on CellInfo parser; test live notification and baseband data on physical phone.
- **Document:** Record observed device metric ranges in `docs/device-compatibility.md`.
- **Verify:** Confirm values update reliably during mobility without crashing or memory leaks.

---

## Milestone 3 — Connectivity Probe Engine

**Objective:** Implement the staged connectivity probe that sequentially tests DNS resolution → TCP handshake → TLS handshake → HTTP request → data transfer. Each stage is independently timed and its failure (if any) is precisely categorized.

**Components Involved:**
- `ConnectivityProbeEngine` — OkHttp-based probe engine
- `ProbeEventListener` — OkHttp `EventListener` subclass for per-stage timing
- `ProbeResult` data class (stage timings, failure stage, failure reason)
- `ServerHealthChecker` — calls `/api/v1/health` before classifying failures
- Integration with `RadioMeasurementService` to pair probes with radio snapshots

**Dependencies:** Milestone 2

**Estimated Duration:** 4–5 days

**Expected Deliverable:** App performs multi-stage probes and correctly identifies failure stage. Health check runs before each probe session.

**Acceptance Criteria:**
- [ ] Probe correctly measures and records latency for each stage independently (DNS, TCP, TLS, HTTP TTFB, transfer)
- [ ] When a stage fails, the failure stage is recorded and subsequent stages are skipped
- [ ] `failure_reason` captures the OS-level exception message (e.g., `"UnknownHostException: Unable to resolve host"`)
- [ ] `ServerHealthChecker` calls `/api/v1/health` at session start; `server_reported_healthy` field set correctly
- [ ] If server reports `"unavailable"`, probe failures are still recorded but marked with `server_reported_healthy: false` — phantom classification will be suppressed
- [ ] Probe timeout is configurable (default: 10 seconds total)
- [ ] Probe interval is configurable (default: 60 seconds; 30 seconds for controlled experiments)
- [ ] Daily probe budget limit enforced by the session manager (default: 100 probes/day)
- [ ] Unit tests cover: successful probe, DNS failure, TCP failure, TLS failure, HTTP 5xx response, server unavailable during health check

**Testing Approach:**
- Unit tests with mocked OkHttp responses using MockWebServer (OkHttp's test library). Inject failures at specific stages by configuring MockWebServer responses.
- Integration tests against real probe endpoint (the live FastAPI health endpoint from M1).
- Failure injection testing: disable WiFi → verify DNS failure recorded → re-enable WiFi → verify probe succeeds.
- Brief airplane mode test: 5-second airplane mode during probe → verify `failure_stage: "DNS"` recorded correctly.

**Developer Milestone Workflow:**
- **Implement:** Create `ConnectivityProbeEngine` and `ProbeEventListener` with OkHttp.
- **Test:** Write MockWebServer unit tests simulating DNS, TCP, and TLS dropouts.
- **Document:** Record exact stage definitions and failure enum mapping in code comments.
- **Verify:** Validate timing accuracy by running against local FastAPI health endpoint.

---

## Milestone 4 — Local Storage and Offline Queue

**Objective:** Implement Room database persistence, measurement pairing logic (associating radio snapshots with connectivity probes taken within the same time window), and an upload queue that buffers measurements when no network is available.

**Components Involved:**
- Room entities: `SurveySession`, `RadioMeasurement`, `ConnectivityProbe`, `UploadQueueItem`
- Room DAOs: `SurveySessionDao`, `RadioMeasurementDao`, `ConnectivityProbeDao`, `UploadQueueDao`
- `MeasurementRepository` — coordinates pairing and persistence
- Pairing logic: Associate a radio measurement with probes taken within ±5 seconds
- `UploadQueueManager` — tracks which sessions/batches are pending upload
- `AppDatabase` — Room database singleton with Hilt injection

**Dependencies:** Milestone 3

**Estimated Duration:** 4–5 days

**Expected Deliverable:** Measurements persist across app restarts. Upload queue tracks pending records. Pairing logic correctly associates radio + connectivity records into uploadable batches.

**Acceptance Criteria:**
- [ ] Measurements stored to Room database survive app process restart
- [ ] Radio measurements and connectivity probes are correctly paired: a probe taken within ±5 seconds of a radio snapshot is associated with that snapshot
- [ ] Un-paired records (e.g., probe taken >5 seconds after nearest radio snapshot) are stored separately and flagged as `is_paired: false`
- [ ] Upload queue correctly tracks `PENDING`, `IN_FLIGHT`, and `UPLOADED` states
- [ ] `UploadQueueItem` records are not deleted until server confirms acceptance (202 response)
- [ ] In-memory database tests verify DAO operations (insert, query, delete, update status)
- [ ] Database migration test: verify schema upgrade does not corrupt existing data (at least one migration test with a pre-populated test database)
- [ ] Offline buffering: simulate no network → measurements accumulate in queue → restore network → queue drains automatically

**Testing Approach:**
- Room in-memory database tests using `Room.inMemoryDatabaseBuilder` in JUnit 5. Test all DAO operations with boundary cases (empty tables, duplicate inserts, large batches).
- Pairing logic unit test with synthetic timestamps: verify correct pairing when radio and probe are within 5s; verify no pairing when gap exceeds 5s.
- Offline buffering test: set a flag to block upload → accumulate 10 measurements → unblock → verify all 10 appear in upload queue with correct status.

**Developer Milestone Workflow:**
- **Implement:** Define Room entities, DAOs, and database migrations; implement `MeasurementRepository` pairing.
- **Test:** Execute JUnit in-memory Room tests and simulated offline accumulation.
- **Document:** Ensure Room entity definitions match `docs/database-schema.md`.
- **Verify:** Force-stop the Android app while surveying, restart, and confirm queued records remain intact.

---

## Milestone 5 — Backend Ingestion

**Objective:** Implement the FastAPI batch upload endpoint, SQLite schema, and storage layer. The Android app's upload worker must successfully POST measurements to the backend, which stores them and enforces rate limiting and idempotency.

**Components Involved:**
- `IngestRouter` — FastAPI router at `/api/v1/measurements/batch`
- Pydantic request models: `BatchUploadRequest`, `MeasurementRecord`, `RadioMeasurementData`, `ConnectivityProbeData`
- SQLite schema: `survey_sessions`, `radio_measurements`, `connectivity_probes`, `upload_batches`, `contributors`
- `MeasurementRepository` (Python) — CRUD operations via SQLAlchemy
- `ContributorRepository` — contributor lookup and registration
- Duplicate detection: `ON CONFLICT DO NOTHING` / upsert by `measurement_id`
- Rate limit tracking: per-contributor daily and hourly measurement counts
- Android `UploadWorker` (WorkManager) — batches pending queue items and POSTs them

**Dependencies:** Milestone 4

**Estimated Duration:** 5–6 days

**Expected Deliverable:** Android app successfully uploads batches to the backend. Backend stores measurements, enforces rate limiting, and returns consistent responses to re-uploads.

**Acceptance Criteria:**
- [ ] `POST /api/v1/measurements/batch` returns `202 Accepted` with correct `accepted`/`flagged`/`rejected` counts
- [ ] Measurements stored in SQLite with correct schema; queryable by `h3_index`, `contributor_id`, `measured_at`
- [ ] Re-uploading the same `measurement_id` returns the same status without creating a duplicate record
- [ ] Rate limit enforced: submitting >100 measurements per UTC day returns `429 RATE_LIMIT_EXCEEDED_DAY`
- [ ] Rate limit enforced: submitting >50 measurements per hour returns `429 RATE_LIMIT_EXCEEDED_HOUR`
- [ ] Invalid payload (missing required field) returns `400 VALIDATION_FAILED` with field-level `details`
- [ ] Android `UploadWorker` retries on 5xx responses with exponential backoff; does not retry on 400 or 429
- [ ] `UploadWorker` marks `UploadQueueItem` as `UPLOADED` only after receiving `202 Accepted`
- [ ] SQLite WAL mode enabled on first connection

**Testing Approach:**
- Backend: `pytest` with `httpx.AsyncClient` test client. Parametrized tests for: valid batch, oversized batch, duplicate batch, rate limit trigger, missing required fields, invalid H3 index.
- Idempotency test: submit batch → record `batch_id` → submit same batch again → verify measurement count unchanged in DB; verify same per-measurement status returned.
- Rate limit test: submit 50 measurements → verify success → submit 1 more → verify 429.
- Android: WorkManager test with `TestListenableWorkerBuilder`; mock Retrofit to return 202, 429, 500 and verify UploadWorker behavior.

**Developer Milestone Workflow:**
- **Implement:** Write FastAPI routes, Pydantic validation schemas, and Android `UploadWorker`.
- **Test:** Run pytest test suite for batch upload, rate limits, and idempotency; run WorkManager tests.
- **Document:** Verify interactive OpenAPI Swagger UI at `http://localhost:8000/docs`.
- **Verify:** Perform a live end-to-end test: survey on phone → trigger UploadWorker → verify rows in SQLite DB.

---

## Milestone 6 — Validation and Aggregation

**Objective:** Implement the backend validation pipeline that inspects each submitted measurement for sanity violations, and the aggregation service that groups validated measurements by H3 cell, operator, network type, and time period to produce `geographic_aggregates`.

**Components Involved:**
- `ValidationService` — applies validation rules to each measurement
  - Duplicate check (by `measurement_id`)
  - Timestamp check (within 48 hours)
  - Impossible movement check (consecutive measurements from same contributor exceeding 200 km/h)
  - Signal value range check (RSRP, RSRQ, SINR bounds)
  - Rate limit check (re-checked server-side)
- `ValidationEvent` table — log of every validation decision for auditability
- `AggregationService` — periodic aggregation job
  - Groups measurements by `(h3_index, operator_mcc_mnc, network_type, period_date)`
  - Computes: total observations, successes, failures, failure stage counts, median latency
  - Populates `geographic_aggregates` table
- `geographic_aggregates` SQLite table schema

**Dependencies:** Milestone 5

**Estimated Duration:** 5–6 days

**Expected Deliverable:** Invalid records are flagged with correct reasons and logged. Aggregation job produces correct per-hexagon statistics from known test data.

**Acceptance Criteria:**
- [ ] Each validation rule independently flags the correct records; records failing validation are set to `FLAGGED` or `REJECTED` status (see severity table in design docs)
- [ ] `ValidationEvent` row created for every status transition with reason code and timestamp
- [ ] Impossible movement flag raised (not rejection — flag only) when consecutive measurements imply speed > 200 km/h
- [ ] `AggregationService` correctly counts success and failure episodes per hexagon per day
- [ ] `geographic_aggregates` table populated with correct `success_count`, `failure_count`, `total_observations`, `failure_stage_dns`, `failure_stage_tcp`, etc.
- [ ] h3-py correctly computes cell membership; resolution 9 verified on real coordinates
- [ ] Aggregation excludes `REJECTED` measurements; includes `ACCEPTED`; optionally includes `FLAGGED` based on config
- [ ] Parametrized pytest tests for each validation rule with known-good and known-bad inputs
- [ ] Aggregation test with synthetic dataset of 20 measurements across 3 hexagons verifies correct output

**Testing Approach:**
- Parametrized `pytest` tests for every validation rule. For each rule: provide at least one input that passes, one that fails, and one at the boundary condition.
- Aggregation test: insert known measurements into test DB → run `AggregationService` → verify `geographic_aggregates` rows match expected values.
- h3-py test: verify that two coordinates known to be in the same H3 resolution-9 cell produce the same `h3_index`.

**Developer Milestone Workflow:**
- **Implement:** Write `ValidationService` rules, `ValidationEvent` audit table, and `AggregationService` H3 grouping.
- **Test:** Run parametrized pytest tests for all boundary conditions and movement speed checks.
- **Document:** Log all validation error codes and audit behaviors in code docstrings.
- **Verify:** Run aggregation on synthetic test records; verify SQLite `geographic_aggregates` entries match expected counts.

---

## Milestone 7 — Phantom-Coverage Detection

**Objective:** Implement the rule-based phantom-coverage classification engine that evaluates each geographic aggregate and assigns one of the defined coverage states, with a human-readable explanation attached to every result.

**Components Involved:**
- `PhantomCoverageDetector` — stateless classifier applied per aggregate row
- Classification rules:
  - Rule 1: Signal present (RSRP > threshold) + success rate low → PHANTOM_COVERAGE
  - Rule 2: Signal present + success rate moderate → DEGRADED_COVERAGE
  - Rule 3: Signal present + success rate high → GOOD_COVERAGE
  - Rule 4: Signal absent + success rate low → NO_COVERAGE (not phantom)
  - Rule 5: Signal present but too few observations → INSUFFICIENT_EVIDENCE
  - Rule 6: Server known unhealthy during failure period → suppress phantom classification
  - Rule 7: Failure stage = DNS only → may indicate DNS hijack subcategory
- Configurable thresholds: RSRP cutoffs, success rate cutoffs, minimum observation counts (loaded from `config.toml`)
- `phantom_evidence_json` generation: structured record of which rules fired and why
- Server health integration: suppress phantom classification when server was unavailable

**Dependencies:** Milestone 6

**Estimated Duration:** 4–5 days

**Expected Deliverable:** All 7 coverage states correctly classified. Every result has machine-readable evidence JSON. Thresholds adjustable without code changes.

**Acceptance Criteria:**
- [ ] All 7 coverage states (`GOOD_COVERAGE`, `DEGRADED_COVERAGE`, `PHANTOM_COVERAGE`, `NO_COVERAGE`, `SIGNAL_ONLY`, `PARTIAL_PHANTOM`, `INSUFFICIENT_EVIDENCE`) are reachable via the classification rules
- [ ] Every classification result has a `phantom_evidence_json` field with: each rule's name, whether it fired (bool), and the input value that triggered it
- [ ] Thresholds (`rsrp_good_threshold_dbm`, `success_rate_phantom_threshold`, `success_rate_degraded_threshold`, `min_observations_for_classification`) are defined in `config.toml` and read at startup — no hardcoded thresholds in source
- [ ] When `server_reported_healthy: false` appears on a majority of failure probes in a hexagon, phantom classification is suppressed (result becomes `AMBIGUOUS_SERVER_FAULT`)
- [ ] Unit tests cover all 7 classification outcomes with synthetic aggregate inputs
- [ ] Boundary condition tests: aggregate exactly at threshold → verify correct state
- [ ] Server unavailability suppression test: inject `server_reported_healthy: false` on all failures → verify no `PHANTOM_COVERAGE` output
- [ ] Insufficient observation test: aggregate with 4 observations → verify `INSUFFICIENT_EVIDENCE` even if signal looks phantom

**Testing Approach:**
- Unit tests with synthetic `GeographicAggregate` objects; parametrize over (signal_strength, success_rate, server_healthy, observation_count) combinations.
- Boundary condition table: test at exactly `success_rate_phantom_threshold` ± 0.001.
- Configuration test: change threshold in `config.toml` → re-run classifier → verify different classification for the same input data.

**Developer Milestone Workflow:**
- **Implement:** Write `PhantomCoverageDetector` rules and externalize thresholds to `config.toml`.
- **Test:** Run unit test matrix covering all 7 states, threshold boundaries, and server-unhealthy suppression.
- **Document:** Document all rule trigger criteria and the exact schema of `phantom_evidence_json`.
- **Verify:** Change a threshold in `config.toml` and verify deterministic reclassification without code changes.

---

## Milestone 8 — Statistical Confidence Calculations

**Objective:** Implement Beta-Binomial Bayesian credible interval calculation for connectivity success rates. Apply publication threshold enforcement so that low-confidence hexagons are excluded from public map output.

**Components Involved:**
- `BetaBinomialEstimator` (Python) — computes posterior parameters and credible interval
  - Prior: Beta(1, 1) — uniform (uninformative)
  - Posterior update: alpha = 1 + successes, beta = 1 + failures
  - 95% credible interval: `scipy.stats.beta.interval(0.95, alpha, beta)`
- Episode aggregation strategy implementation:
  - A "measurement episode" = all probes within a 30-second window
  - Per-episode outcome: success (1 if any probe succeeded), failure (1 if all failed)
  - Use episode counts (not individual probe counts) as `n` in Beta model
- `geographic_aggregates` table updated with: `beta_alpha`, `beta_beta`, `ci_lower_95`, `ci_upper_95`, `success_rate` (posterior mean)
- Publication threshold enforcement in `GET /api/v1/map/hexagons`:
  - Minimum 5 observations (episodes)
  - Minimum 3 distinct contributors
  - Hexagons below threshold excluded from public response

**Dependencies:** Milestone 7

**Estimated Duration:** 3–4 days

**Expected Deliverable:** Bayesian CI computed for all aggregates. Public map endpoint excludes below-threshold hexagons. `geographic_aggregates` table fully populated.

**Acceptance Criteria:**
- [ ] `BetaBinomialEstimator` correctly computes posterior parameters: for 8 successes and 2 failures with uniform prior, alpha = 9.0, beta = 3.0, mean = 0.75
- [ ] 95% credible interval computed correctly using `scipy.stats.beta.interval`; verified against known reference values
- [ ] Episode aggregation: multiple probes within a 30-second window counted as one episode; only the episode outcome (success/failure) used in Beta model
- [ ] `geographic_aggregates.ci_lower_95` and `ci_upper_95` populated for all aggregates
- [ ] `GET /api/v1/map/hexagons` excludes any hexagon with `total_observations < 5` or `distinct_contributors < 3`
- [ ] `GET /api/v1/diagnostics/hexagons/{h3_index}/detail` (admin) returns data for hexagons below threshold, including `below_publication_threshold: true` flag
- [ ] Unit test: Beta(1,1) prior, 0 successes, 0 failures → mean = 0.5, wide CI
- [ ] Unit test: 100 successes, 0 failures → CI very narrow around 1.0
- [ ] Unit test: 5 successes, 95 failures → CI clearly below 0.1
- [ ] Publication threshold test: hexagon with 4 observations → not in `/map/hexagons` response; hexagon with 5 observations from 3 contributors → present

**Testing Approach:**
- Unit tests for `BetaBinomialEstimator` with known inputs and expected outputs (computed independently with scipy in a Jupyter notebook, then hardcoded as expected values in test).
- Simulation test: generate 100 synthetic episodes with true success rate of 0.3 → verify 95% CI contains 0.3 (run 50 times; at least 47 must contain true rate).
- Integration test: submit synthetic measurements → run aggregation → run estimator → query `/map/hexagons` → verify only threshold-passing hexagons appear.

**Developer Milestone Workflow:**
- **Implement:** Write `BetaBinomialEstimator` using `scipy.stats.beta` and integrate with aggregation pipeline.
- **Test:** Run simulation tests verifying interval coverage; test publication threshold filter on map endpoint.
- **Document:** Record Bayesian updating mathematical model and episode assumptions in codebase docs.
- **Verify:** Query `/api/v1/map/hexagons` and verify that low-observation hexagons are filtered out.

---

## Milestone 9 — Interactive Coverage Map

**Objective:** Implement the React + Leaflet dashboard with hexagon overlay, color-coded quality visualization, detail panels, and filter controls. The dashboard must fetch live data from the backend and present it in an intuitive, responsive layout.

**Components Involved:**
- React app (Vite + TypeScript) with Leaflet map as primary view
- H3-js library for server-side GeoJSON conversion (H3 index → hexagon polygon coordinates)
- Hexagon rendering: GeoJSON layer on Leaflet map
- Color-coded overlay: coverage status → color (e.g., green = GOOD, orange = DEGRADED, red = PHANTOM, grey = INSUFFICIENT)
- Info panel: click hexagon → side panel shows details (status, success rate, CI bounds, observation count, failure stage breakdown)
- Filter controls: operator dropdown, network type dropdown, date range picker
- API client: typed fetch wrapper for `/api/v1/map/hexagons` and `/api/v1/map/hexagons/{h3_index}`
- Basic operator diagnostics view (admin-only view, behind config flag): calls `/api/v1/diagnostics/summary`

**Dependencies:** Milestone 8

**Estimated Duration:** 5–6 days

**Expected Deliverable:** Dashboard renders live data from backend with correct color coding. Click-to-inspect shows CI and observation counts. Filters work. Loads in < 3 seconds on campus Wi-Fi.

**Acceptance Criteria:**
- [ ] Map displays hexagon polygons for all published hexagons with correct color based on `phantom_coverage_status`
- [ ] Color legend is visible on the map; maps each status to its color
- [ ] Clicking a hexagon opens a detail panel showing: status, success rate, 95% CI bounds, total observations, distinct contributors, failure stage breakdown, last observed timestamp
- [ ] `INSUFFICIENT_EVIDENCE` hexagons are **not** shown on the public map view (consistent with API behavior)
- [ ] Operator filter correctly fetches only data for selected MCC+MNC
- [ ] Network type filter works (LTE, NR, etc.)
- [ ] Date range filter applies `period` query parameter correctly
- [ ] Dashboard loads in < 3 seconds on a 50 Mbps connection
- [ ] Dashboard is usable on a 1280×800 desktop screen (minimum supported resolution)
- [ ] Unit tests: `hexagonToGeoJSON()` conversion produces valid GeoJSON Polygon geometry for a known H3 index
- [ ] Unit tests: color mapping function returns correct color for each status value
- [ ] Unit tests: API client fetch handles 500 error gracefully (error state shown, no crash)

**Testing Approach:**
- Unit tests with Vitest for: H3-to-GeoJSON conversion, color mapping, API client error handling.
- Manual visual testing with synthetic backend data: pre-populate backend with ≥10 hexagons across all status types → verify each renders correctly.
- Responsive layout test: Chrome DevTools device emulator for 1280px and 1920px widths.
- Performance test: Chrome DevTools Network tab → measure initial load time with 50-hexagon response.

**Developer Milestone Workflow:**
- **Implement:** Build React UI components, Leaflet map layer, H3-js polygon converter, and filter controls.
- **Test:** Write Vitest unit tests for GeoJSON conversion; test responsiveness in browser dev tools.
- **Document:** Add component documentation and API client types.
- **Verify:** Connect dashboard to local backend and confirm clicking a hexagon reveals accurate statistics and CI bounds.

---

## Milestone 10 — Field Evaluation and Testing

**Objective:** Conduct real campus field measurements, perform end-to-end system validation, evaluate phantom-coverage detection accuracy, measure performance characteristics (battery, data consumption), and document findings.

**Components Involved:**
- All components integrated and running
- Field testing protocol (defined measurement routes across campus)
- Battery consumption logging (`BatteryHistorian` or `adb dumpsys batterystats`)
- Data consumption logging (`adb shell cat /proc/net/dev`)
- False positive analysis procedure
- `docs/field-evaluation-report.md` write-up

**Dependencies:** Milestone 9

**Estimated Duration:** 5–7 days

**Expected Deliverable:** ≥200 real measurements accepted by backend. ≥1 suspected phantom-coverage area identified and confirmed across test runs. Full field evaluation report committed to `docs/`.

**Acceptance Criteria:**
- [ ] ≥200 real measurements accepted by backend (`status: "ACCEPTED"`) from campus field sessions
- [ ] ≥3 distinct pseudonymous contributors participated (solo developer running multiple sessions + volunteer classmates/friends running the Android app during campus routes)
- [ ] At least one suspected phantom-coverage area identified (location where signal is strong but connectivity fails consistently) and confirmed as `PHANTOM_COVERAGE` by the backend classifier
- [ ] The identified phantom area is reproduced across distinct survey sessions / contributors
- [ ] Battery drain measured at < 8% over a 30-minute active survey session (measured via BatteryHistorian or manual battery level logging)
- [ ] Mobile data consumed per 30-minute session logged (target: < 5 MB)
- [ ] Manual verification: ≥20 hexagon classifications manually reviewed; developer visits location and independently assesses connectivity; results compared to system classification
- [ ] No false phantom classification observed when server is intentionally taken offline during a field session
- [ ] `docs/field-evaluation-report.md` written, including: measurement locations, session summaries, classification results, any anomalies, limitations, and next steps

**Testing Approach:**
- Field testing protocol: define 3–5 specific walking routes across campus. Each route is walked under varying cellular conditions. Routes should include: (a) areas expected to have good coverage, (b) areas with known dead spots, (c) areas with reported "looks like signal but no data" behavior.
- Server-offline false-positive test: start field session → midway through, stop the backend server → continue collecting data → restart server → upload → verify no phantom classifications appear for the period when server was offline.
- Comparative analysis: compile a table of [h3_index, manual_assessment, system_classification, agreement (Y/N)].

**Developer Milestone Workflow:**
- **Implement:** Coordinate field testing routes; deploy backend locally or to cloud VM.
- **Test:** Walk campus routes with Android phone running live surveys; log battery and data usage.
- **Document:** Write `docs/field-evaluation-report.md` detailing findings, graphs, and classification results.
- **Verify:** Validate that the end-to-end pipeline operates smoothly from phone to dashboard without data loss.

---

## Workstream Organisation for a Solo Developer

To maintain high code quality and architectural hygiene without getting overwhelmed, development is structured into four distinct, loosely coupled workstreams handled sequentially:

| Workstream | Technology Stack | Milestones Involved | Core Responsibilities |
|---|---|---|---|
| **1. Android Client Workstream** | Kotlin, Jetpack Compose, Room, TelephonyManager, OkHttp, WorkManager | M0, M2, M3, M4 | Collect cell radio metrics, execute staged connectivity probes, persist to local Room DB, manage deferred background uploads. |
| **2. Backend Workstream** | Python, FastAPI, SQLite, SQLAlchemy, Pydantic | M1, M5 | Expose REST endpoints, enforce rate limits, handle idempotent uploads, persist raw records in SQLite. |
| **3. Processing & Analytics Workstream** | Python, H3-py, scipy (Beta-Binomial), Rule Engine | M6, M7, M8 | Validate incoming records, aggregate into H3 hexes, evaluate phantom-coverage rules, compute Bayesian credible intervals. |
| **4. Web Dashboard Workstream** | React, TypeScript, Leaflet, H3-js, Vite | M9 | Fetch aggregated GeoJSON, render interactive color-coded hexagons, provide inspection panels and filter controls. |
| **5. Integration & Field Evaluation** | End-to-End System, Android APK, Campus Routes | M10 | Conduct empirical measurements, evaluate false positives, verify phantom hotspots, document findings in evaluation report. |

### Solo Development Principles:
1. **One Workstream at a Time:** Complete the current workstream milestone before switching contexts (e.g., do not write frontend code while building the Android radio service).
2. **Contract-Driven Development:** M1 establishes the Pydantic request/response models and OpenAPI specifications; the Android client and React dashboard conform strictly to these contracts, preventing integration mismatch.
3. **Automated Verification:** Write unit tests for data parsing, validation rules, and statistical math as they are built, ensuring regression safety when returning to a component later.
4. **Clean Decoupling:** Keep SQLite storage, FastAPI routing, and the detection logic modular so components can be tested and debugged in isolation.

---

## Risk Register

| Risk | Likelihood | Impact | Mitigation |
|------|-----------|--------|------------|
| `CellInfo` returns `Integer.MAX_VALUE` on test devices — no real signal values available | High | Medium | Test on physical device from day 1 (M0); design null-safe parsing in M2; display "N/A" rather than fabricating values; document which metrics the device provides in `docs/device-compatibility.md` |
| Backend SQLite concurrency under concurrent uploads from multiple field contributors | Medium | Low | Enable WAL mode in M5; prototype has few concurrent contributors (≤5); if contention observed, add retry logic in UploadWorker |
| H3 library version mismatch between Android (h3-java), Python (h3-py), and JavaScript (h3-js) | Medium | Medium | Pin exact versions in M1; document in `CONTRIBUTING.md`; write cross-platform test: same coordinates fed to all three libraries must produce same `h3_index` |
| Privacy threshold (≥5 obs, ≥3 contributors) prevents showing any campus data with only 1 primary developer | Medium | High | Recruit 2 volunteer classmates or friends to install the APK and walk a test route, or rotate pseudonymous contributor ID during distinct route runs; admin diagnostic view available without threshold |
| Battery drain too high for usable 30-minute field sessions (target < 8%) | Medium | High | Tune probe frequency in M3 (default: one probe per 60 seconds; 30 seconds for short experiments); test with BatteryHistorian; expose probe interval and daily budget as configurable settings; reduce GPS sampling rate when stationary |
| Android version fragmentation — 5G NR APIs (`CellInfoNr`) require API 29+ | High | Low | Design `CellInfoNr` parsing with graceful null fallback from day 1 (M2); focus on LTE which is consistent across Android 8+; clearly document minimum supported API level (API 28) |
| Backend deployment issues prevent field testing | Low | High | Test backend deployment on a cheap cloud VM or local tunnel (e.g. ngrok / Cloudflare Tunnel) before M10 |
| H3 resolution-9 hexagons too coarse or too fine for campus study area | Low | Medium | Visualize campus on H3 resolution-9 grid in M1 (before committing to it); compare with resolution 8; note ADR-005 acknowledges this tradeoff |

---

*End of Phase 1 Implementation Roadmap*
