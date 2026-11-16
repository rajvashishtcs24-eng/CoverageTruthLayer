# Coverage Truth Layer — Phase 1 Architecture

> [!IMPORTANT]
> This document describes the architecture for the **first working prototype** of the Coverage Truth Layer system. It is intentionally scoped to a college-campus deployment with a small contributor base. Many production concerns (ML inference, multi-tenancy, operator integrations) are deferred to future phases.

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Problem Definition](#2-problem-definition)
3. [Scope of First Prototype](#3-scope-of-first-prototype)
4. [Functional Requirements](#4-functional-requirements)
5. [Non-Functional Requirements](#5-non-functional-requirements)
6. [High-Level Architecture](#6-high-level-architecture)
7. [Component Responsibilities](#7-component-responsibilities)
8. [Technology Choices and Justification](#8-technology-choices-and-justification)
9. [End-to-End Data Flow](#9-end-to-end-data-flow)
10. [Android Architecture](#10-android-architecture)
11. [Backend Architecture](#11-backend-architecture)
12. [Dashboard Architecture](#12-dashboard-architecture)
13. [Database Architecture](#13-database-architecture)
14. [Privacy and Security Design](#14-privacy-and-security-design)
15. [Battery Management Design](#15-battery-management-design)
16. [Android API Feasibility — Critical Analysis](#16-android-api-feasibility--critical-analysis)
17. [Limitations and Assumptions](#17-limitations-and-assumptions)
18. [Future Extension Points](#18-future-extension-points)

---

## 1. Project Overview

**Coverage Truth Layer** is an open, empirical cellular-coverage measurement platform. Its goal is to replace carrier-reported signal maps — which reflect theoretical radio propagation — with ground-truth measurements of actual usable connectivity collected by real devices in real conditions.

The system consists of:
- An **Android measurement app** that runs foreground survey sessions, collecting radio signal metrics alongside active connectivity probes.
- A **FastAPI backend** that ingests, validates, and aggregates measurements.
- A **React + Leaflet dashboard** that renders an interactive coverage-truth map, highlighting areas of phantom coverage.

### Why It Matters

Carriers publish coverage maps based on propagation models. These maps show where a signal *should* reach, not where a user can reliably complete a DNS lookup, load a webpage, or make a VoIP call. The gap between "five bars" and "actually works" is real, pervasive, and poorly understood by end users, campus IT, and policy makers.

Coverage Truth Layer makes this gap visible and quantifiable.

---

## 2. Problem Definition

### 2.1 The Gap Between Signal and Connectivity

A mobile device displaying full signal bars does not guarantee usable connectivity. Signal strength (RSRP) measures the received reference signal power from the base station. It says nothing about:

- Whether the core network is routing traffic correctly.
- Whether DNS resolvers are reachable.
- Whether congestion in the RAN (Radio Access Network) or core is throttling throughput.
- Whether TLS handshakes complete in reasonable time.
- Whether the measurement endpoint itself is healthy.

### 2.2 Defining Phantom Coverage

> **Phantom Coverage**: A geographic area in which a device consistently reports strong radio signal (e.g., RSRP ≥ −95 dBm for LTE) but consistently fails to complete basic connectivity operations (DNS resolution, TCP connection, TLS handshake, or HTTP transfer), after controlling for server-side health.

Phantom coverage is a **systemic, reproducible** failure. It is not:
- A single transient failure on one device.
- A failure caused by the measurement endpoint being down.
- Weak signal leading to poor connectivity (expected behaviour).

### 2.3 Why This Is Non-Trivial

Carrier maps are generated from RF propagation models calibrated against drive-test data. They show theoretical signal reach, not empirical quality. The following failure modes illustrate the gap:

| Failure Mode | Signal Bars | Root Cause | Detectable By |
|---|---|---|---|
| DNS failure | High | CGNAT misconfiguration, DNS hijacking | DNS probe timing out |
| TCP timeout | High | Routing blackhole, firewall policy | TCP SYN with no ACK |
| TLS failure | High | MITM proxy, cert misconfiguration | TLS handshake error |
| Server unavailability | High | Our probe server down | Server health check |
| RAN congestion | High | Overloaded cell sector | High latency + low throughput at strong RSRP |
| Core network congestion | High | Backhaul saturation | Intermittent success, high p95 latency |
| Device configuration issue | High | Incorrect APN, carrier config mismatch | Per-device anomaly detection |
| Carrier throttling | High | Fair-use policy enforcement | Consistently capped throughput |

Each of these looks identical from the user's perspective: the bars are full, but nothing works.

---

## 3. Scope of First Prototype

### 3.1 In Scope

| Capability | Detail |
|---|---|
| Android measurement app | Foreground survey sessions; Kotlin + Jetpack Compose |
| Radio signal collection | RSRP, RSRQ, RSSNR (LTE); SS-RSRP, SS-RSRQ, SS-SINR (5G NR) via `TelephonyManager` |
| Connectivity probing | DNS → TCP → TLS → HTTPS → Transfer pipeline against controlled endpoint |
| Local offline storage | Room (SQLite) for buffering measurements before upload |
| Deferred upload | WorkManager with network + battery constraints |
| Backend ingestion | FastAPI REST API; SQLite storage |
| Validation | Duplicate detection, timestamp replay, implausible signal checks |
| Geographic aggregation | H3 resolution 9 hexagons (~174m); aggregate statistics per cell per day |
| Phantom-coverage detection | Rule-based: signal threshold + probe success rate + latency thresholds |
| Statistical estimation | Beta-Binomial posterior for probe success rate with 95% credible interval |
| Dashboard | React + TypeScript + Leaflet; H3 hex map; phantom-coverage overlay |
| Privacy controls | UUID v4 contributor IDs; H3 coarsening on-device; no IMEI/IMSI; minimum-sample thresholds |

### 3.2 Explicitly Out of Scope

| Capability | Rationale for Deferral |
|---|---|
| ML / Gaussian-process spatial inference | Requires sufficient data density and significant engineering; deferred to Phase 2 |
| Play Integrity API attestation | Anti-spoofing important at scale; complexity not justified for campus prototype |
| Nationwide or multi-campus mapping | Infrastructure and contributor scale not available yet |
| Microservices / distributed backend | Single-process FastAPI sufficient for prototype scale |
| Operator fault-ticket generation | Requires carrier API partnerships |
| Automated routing to better signal | Out of scope for a measurement tool |
| PostgreSQL + PostGIS | Migration triggered by concurrent write contention or spatial proximity needs; SQLite sufficient initially |

---

## 4. Functional Requirements

1. **FR-01 — Radio Measurement Collection**: The app SHALL collect `CellInfo` records from `TelephonyManager`, including RSRP, RSRQ, RSSNR for LTE and SS-RSRP, SS-RSRQ, SS-SINR for 5G NR, on cell-change events and on a 30-second timer.

2. **FR-02 — Connectivity Probe Execution**: The app SHALL execute staged connectivity probes (DNS lookup → TCP connect → TLS handshake → HTTP GET → data transfer) against a controlled, health-monitored endpoint. Each probe stage SHALL record duration in milliseconds and failure stage.

3. **FR-03 — Measurement Pairing**: Each connectivity probe SHALL be paired with the nearest-in-time radio measurement within a 5-second window. Unpaired probes SHALL be retained with a null radio measurement reference.

4. **FR-04 — Session Management**: The app SHALL support discrete survey sessions with explicit start and stop. Sessions SHALL track start time, end time, measurement count, operator name, device model, Android version, and upload status.

5. **FR-05 — Local Offline Storage**: All measurements and probes SHALL be persisted to a local Room database immediately upon collection, before any upload attempt.

6. **FR-06 — Deferred Upload**: The app SHALL schedule upload of pending measurements via WorkManager, triggered when network connectivity is available. Upload SHALL be retried on failure with exponential backoff.

7. **FR-07 — Backend Ingestion**: The backend SHALL expose a `POST /api/v1/measurements/batch` endpoint that accepts batches of radio measurements and connectivity probes in JSON format, associated with a contributor UUID.

8. **FR-08 — Server-Side Validation**: The backend SHALL validate ingested data for: duplicate measurement IDs (idempotency), implausible signal values, timestamp replay attacks, impossible movement (location jumps), and rate-limit violations.

9. **FR-09 — Geographic Aggregation**: The backend SHALL aggregate validated measurements into H3 resolution 9 hexagons, computing per-cell-per-day statistics: total observations, probe success rate, median and p95 latency, median RSRP, distinct contributors, and Beta-Binomial posterior parameters.

10. **FR-10 — Phantom-Coverage Detection**: The backend SHALL classify each H3 aggregate with a phantom-coverage status using the rule-based pipeline defined in §6.2 of `system-architecture.md`, including an explanation blob.

11. **FR-11 — Dashboard Display**: The dashboard SHALL render an interactive map of H3 hexagons coloured by phantom-coverage status. Users SHALL be able to click a hexagon to view aggregate statistics and the detection rule explanation. A restricted internal research view SHALL allow viewing insufficient-evidence areas without exposing individual contributor traces.

12. **FR-12 — Privacy Controls**: The app SHALL generate a UUID v4 contributor ID on first launch, store it in encrypted SharedPreferences, and allow the user to rotate it. The app SHALL NOT collect IMEI, IMSI, or raw GPS coordinates. All location data SHALL be coarsened to H3 resolution 9 (configurable) on-device before upload.

13. **FR-13 — Contributor Consent Flow**: The app SHALL present an explicit consent screen on first launch, explaining what data is collected, how it is used, and how to delete it.

---

## 5. Non-Functional Requirements

| ID | Requirement | Target |
|---|---|---|
| NFR-01 | Battery consumption | Survey session foreground service: ≤ 5% battery/hour additional drain |
| NFR-02 | Data budget per session | ≤ 2 MB uploaded per 30-minute session; configurable daily probe budgets |
| NFR-03 | Probe frequency | Default 60-second probe interval; 30-second interval permitted for controlled short experiments |
| NFR-04 | Privacy guarantee | No raw GPS, no IMEI/IMSI; contributor ID rotatable; H3 res-9 coarsening (configurable) |
| NFR-05 | Ingestion latency | Batch accepted and stored within 500ms p95 on a single-core VPS |
| NFR-06 | Aggregation latency | Geographic aggregates updated within 5 minutes of batch ingestion |
| NFR-07 | Dashboard refresh | Coverage map refreshes on a 60-second polling interval |
| NFR-08 | Scalability | Support ~100 active contributors, ~50K measurements/day |
| NFR-09 | Maintainability | Codebase comprehensible and maintainable by a single developer; modular architecture allows sequential development without complex cross-service dependencies |
| NFR-10 | Uptime | Backend target: 99% uptime during active research period (single-instance acceptable) |
| NFR-11 | Minimum publication threshold | An H3 cell is displayed publicly only if ≥ 5 observations from ≥ 3 distinct contributors (restricted research view exempt) |

---

## 6. High-Level Architecture

```mermaid
flowchart TD
    subgraph Android["📱 Android App"]
        A1[Survey Session UI]
        A2[RadioMeasurementService\nForeground Service]
        A3[ConnectivityProbeEngine]
        A4[Room Database]
        A5[UploadWorker\nWorkManager]
    end

    subgraph Backend["🖥️ Backend API — FastAPI"]
        B1[Ingest Router]
        B2[Validation Service]
        B3[Aggregation Service]
        B4[Phantom Coverage Detector]
        B5[Map Router]
    end

    subgraph DB["🗄️ SQLite Database"]
        D1[RadioMeasurement]
        D2[ConnectivityProbe]
        D3[GeographicAggregate]
        D4[Contributor]
    end

    subgraph Dashboard["🌐 React Dashboard"]
        R1[Leaflet Map]
        R2[H3 Hex Layer]
        R3[Detail Panel]
        R4[Stats Sidebar]
    end

    A1 --> A2
    A1 --> A3
    A2 --> A4
    A3 --> A4
    A4 --> A5
    A5 -->|POST /api/v1/measurements/batch\nJSON over HTTPS| B1
    B1 --> B2
    B2 --> D1
    B2 --> D2
    B2 --> D4
    B3 -->|reads| D1
    B3 -->|reads| D2
    B3 -->|writes| D3
    B4 -->|reads/writes| D3
    B5 -->|reads| D3
    Dashboard -->|GET /api/v1/map/aggregates\npolling 60s| B5
    R1 --> R2
    R2 --> R3
```

---

## 7. Component Responsibilities

| Component | Responsibility | Technology |
|---|---|---|
| **Survey Session UI** | Start/stop sessions, display live signal metrics, session history | Kotlin, Jetpack Compose |
| **RadioMeasurementService** | Collect CellInfo on events and timer; manage foreground notification | Android Foreground Service, TelephonyManager |
| **ConnectivityProbeEngine** | Execute DNS→TCP→TLS→HTTP→Transfer probes; record per-stage timing | Kotlin coroutines, OkHttp |
| **SurveySessionManager** | Coordinate session lifecycle, pair probes with measurements | Kotlin, Domain layer |
| **MeasurementRepository** | Persist measurements and probes to Room; expose Flow for UI | Room, Kotlin coroutines |
| **UploadWorker** | Batch-upload pending records to backend; retry on failure | WorkManager |
| **FastAPI Ingest Router** | Accept batch uploads; authenticate contributor; enqueue validation | FastAPI, Pydantic |
| **Validation Service** | Dedup, timestamp checks, signal plausibility, rate limiting | Python |
| **Aggregation Service** | Compute per-H3-per-day aggregate statistics; Beta-Binomial estimation | Python, h3-py |
| **Phantom Coverage Detector** | Apply rule-based classification pipeline to aggregates | Python |
| **Map Router** | Serve aggregate GeoJSON for dashboard consumption | FastAPI |
| **React Dashboard** | Render interactive H3 coverage map; display aggregate details | React, TypeScript, Leaflet, h3-js |

---

## 8. Technology Choices and Justification

### 8.1 Kotlin + Jetpack Compose

**Chosen**: Kotlin is the primary Android language. Jetpack Compose is the modern declarative UI toolkit.

**Why**: First-class Google support, strong coroutine integration, type safety. Compose eliminates XML layout boilerplate and integrates naturally with ViewModel state.

**Alternatives rejected**: Java (verbose, no coroutine support), Flutter (cross-platform overhead unnecessary for Android-only prototype, harder to access deep telephony APIs).

### 8.2 Room (Android SQLite ORM)

**Chosen**: Room provides compile-time SQL validation, Flow-based reactive queries, and type-safe DAO interfaces.

**Why**: Lightweight, offline-first, no network dependency. Compile-time query verification prevents silent SQL errors. Integrates with WorkManager's input data model.

**Alternatives rejected**: Realm (proprietary, heavier), raw SQLite (error-prone), DataStore (key-value only, not suitable for relational measurement data).

### 8.3 TelephonyManager

**Chosen**: Android's `TelephonyManager` is the only sanctioned API for accessing cellular signal metrics.

**Why**: Provides `getAllCellInfo()`, `requestCellInfoUpdate()`, and `TelephonyCallback` for event-driven updates. No alternatives exist within the Android SDK for radio layer data.

**Limitations**: Heavily OEM-dependent; some fields return `Integer.MAX_VALUE` as unavailable sentinel. See §16 for detailed API feasibility analysis.

### 8.4 WorkManager

**Chosen**: WorkManager is the recommended Android API for deferrable, guaranteed background work.

**Why**: Handles network and charging constraints declaratively. Survives process death and device reboots. Provides exponential backoff out of the box.

**Alternatives rejected**: `JobScheduler` (lower-level, more boilerplate), `AlarmManager` (not suitable for network-dependent work), direct coroutine launch (not durable across process death).

> [!NOTE]
> WorkManager is **not** suitable for real-time sampling — it is used exclusively for deferred upload and post-session aggregation triggers, not for collecting measurements during a session.

### 8.5 FastAPI (Python)

**Chosen**: FastAPI is a modern Python async web framework with automatic OpenAPI documentation.

**Why**: Rapid development, Pydantic validation built-in, async support for concurrent ingestion, strong ecosystem (SQLAlchemy, h3-py). Familiar to data scientists who may extend the backend.

**Alternatives rejected**: Django REST Framework (heavier, slower iteration), Flask (lacks async, manual validation), Node/Express (developer Python expertise, scientific libraries available in Python).

### 8.6 SQLite (Backend)

**Chosen**: SQLite as the backend database for the prototype.

**Why**: Zero infrastructure overhead (no separate database server). Sufficient for sequential write workloads at campus scale. Human-inspectable file format aids debugging.

**When to migrate to PostgreSQL + PostGIS**:
Migration to PostgreSQL + PostGIS is appropriate when:
- Write contention under concurrent contributors becomes observable (SQLite write-lock constraints).
- Spatial proximity queries (e.g., "find all aggregates within 2km of a point") become a bottleneck and require spatial indexes or PostGIS functions like `ST_DWithin`.
- Advanced spatial functions (such as `ST_Buffer` or spatial joins) are required for specialized analysis.
- Multi-node backend deployment or concurrent external tool access is required.

There is no fixed arbitrary row-count trigger (such as 500K records) — migration will occur when SQLite's architectural constraints become measurable bottlenecks.

### 8.7 H3 (Uber's Hexagonal Hierarchical Spatial Index)

**Chosen**: H3 for geographic aggregation.

**Why**: Hexagonal cells have equal-area and equal-distance-to-neighbour properties that make spatial aggregation fairer than square grids. Multi-resolution hierarchy allows zooming from campus (res 9/10) to city (res 7/8) without re-aggregation. Available as both Android/JVM library and Python `h3-py`. Used by Uber, Cloudflare, and others for geospatial analytics.

**Resolution 9 specifics**: Average hexagon area ~0.105 km² (edge length ~174m). This is appropriate for distinguishing coverage quality within a building cluster or campus zone without exposing precise GPS coordinates. Resolution 9 is used initially and remains configurable in both the backend and client for future comparative experiments.

**Alternatives rejected**: S2 (Google, good but less ergonomic for aggregation), Geohash (rectangular cells, unequal distances), raw lat/lon grid (lossy, non-hierarchical).

### 8.8 React + TypeScript + Leaflet

**Chosen**: React for UI framework, TypeScript for type safety, Leaflet for map rendering with `react-leaflet` bindings.

**Why**: React has the largest ecosystem and strong developer familiarity. Leaflet is a mature, lightweight open-source map library. `h3-js` provides client-side H3 cell rendering. TypeScript prevents a class of data-shape bugs common in dashboard development.

**Alternatives rejected**: Angular (heavier), Vue (smaller ecosystem), Mapbox GL JS (requires paid API key beyond free tier), Google Maps (cost and terms concerns).

### 8.9 REST APIs (JSON over HTTPS)

**Chosen**: REST with JSON payloads for Android ↔ Backend and Backend ↔ Dashboard communication.

**Why**: Universally understood, easy to debug with standard tools (curl, Postman), no special client library needed, works through most corporate firewalls and proxies.

**Alternatives rejected**: gRPC (excellent performance but requires Protobuf toolchain, overkill for prototype scale), GraphQL (over-engineered for the data access patterns here), WebSockets (see §12 for dashboard polling rationale).

---

## 9. End-to-End Data Flow

The following describes the full journey of a measurement from phone to map.

### Step 1 — Radio Measurement Collection
The user starts a survey session. `SurveySessionManager` starts `RadioMeasurementService` as an Android foreground service (with a persistent notification). The service registers a `TelephonyCallback` to receive cell-change events and sets a 30-second coroutine timer as a fallback. On each trigger, it calls `requestCellInfoUpdate()` (Android 9+) to get a fresh `CellInfo` list. For each serving cell, it extracts RSRP, RSRQ, RSSNR (LTE) or SS-RSRP, SS-RSRQ, SS-SINR (5G NR), network type, and operator MCC/MNC. The raw GPS location is immediately coarsened to an H3 resolution-9 index on-device; the raw coordinates are discarded.

### Step 2 — Connectivity Probe Execution
Approximately every 60 seconds (configurable), `ConnectivityProbeEngine` fires a staged connectivity probe:
1. **DNS lookup** of the probe endpoint hostname — records duration and success.
2. **TCP connect** to port 443 — records duration or timeout.
3. **TLS handshake** — records duration or certificate failure.
4. **HTTP GET** request — records response code and time-to-first-byte.
5. **Data transfer** — downloads a small known payload (~1KB); records transfer size and total time.

Each stage records its own duration. If a stage fails, subsequent stages are skipped and `failure_stage` is recorded. The probe also queries the server's `/health` endpoint to determine whether a failure is due to our server being down (and thus not phantom coverage).

### Step 3 — Measurement Pairing
After each probe completes, `ConnectivityProbeEngine` queries the local Room DB for the most recent `RadioMeasurement` with `timestamp_ms` within 5 seconds of the probe's `timestamp_ms`. If found, the probe record is linked via `paired_measurement_id`. If no measurement within the window exists, the probe is stored with a null reference.

### Step 4 — Local Room DB Persistence
Both the `RadioMeasurement` and `ConnectivityProbe` records are written to the Room database with `is_uploaded = 0`. This is the durable, offline-safe storage layer. If the device loses connectivity immediately after, the data is safe.

### Step 5 — WorkManager Upload Trigger
`UploadWorker` is enqueued by WorkManager with constraints: `requiresNetwork = true`. WorkManager monitors network availability and fires the worker when the device is connected. The worker fetches all `is_uploaded = 0` records in batches of up to 100, serialises them to JSON, and POSTs to `POST /api/v1/measurements/batch`.

### Step 6 — Backend Ingestion
The FastAPI `IngestRouter` receives the batch. It authenticates the contributor UUID (creates a `Contributor` record on first sight). It passes the batch to `ValidationService`.

### Step 7 — Validation
`ValidationService` checks:
- **Duplicate detection**: is `measurement_id` or `probe_id` already in the DB? If so, skip (idempotency).
- **Timestamp replay**: is `timestamp_ms` more than 24 hours in the past or in the future? Flag.
- **Implausible signal**: RSRP < −140 or > −44 dBm? Flag.
- **Impossible movement**: do consecutive measurements from this session imply movement faster than physically possible? Quarantine session.
- **Rate limiting**: has this contributor exceeded the daily measurement quota? Rate-limit.

Records are stored with `validation_status` ∈ {ACCEPTED, FLAGGED, QUARANTINED, EXCLUDED}.

### Step 8 — Geographic Aggregation
`AggregationService` runs on a schedule (or triggered by ingestion). For each `h3_index_res9` × `operator_mcc_mnc` × `time_period` group, it computes:
- Total observations, successful probes, failed probes, success rate.
- Median and p95 latency (`http_response_ms`).
- Median RSRP.
- Distinct contributor count.
- Beta-Binomial posterior: `alpha = successful_probes + 1`, `beta = failed_probes + 1`; 95% credible interval via Beta distribution quantiles.

Results are written to `GeographicAggregate`.

### Step 9 — Phantom-Coverage Detection
`PhantomCoverageDetector` reads each `GeographicAggregate` and applies the rule-based pipeline (see `system-architecture.md §6`). It writes a `phantom_coverage_status` and a `phantom_evidence_json` blob explaining which rules fired, with supporting numbers.

### Step 10 — Coverage Truth Map
The React dashboard polls `GET /api/v1/map/aggregates` every 60 seconds. The backend returns a GeoJSON FeatureCollection where each feature is an H3 hexagon with `phantom_coverage_status` and aggregate statistics as properties. Leaflet renders each hexagon with a colour corresponding to its status. Clicking a hexagon opens a detail panel showing the evidence explanation.

---

## 10. Android Architecture

The Android app follows a clean-architecture pattern with four logical layers.

```mermaid
flowchart TD
    subgraph Presentation["Presentation Layer"]
        H[HomeViewModel]
        S[SurveyViewModel]
        Hi[HistoryViewModel]
        M[MapViewModel]
        UI[Compose UI Screens]
    end

    subgraph Domain["Domain Layer"]
        UC1[StartSurveyUseCase]
        UC2[StopSurveyUseCase]
        UC3[GetSessionHistoryUseCase]
        SM[SurveySessionManager]
    end

    subgraph Data["Data Layer"]
        MR[MeasurementRepository]
        DAO1[SurveySessionDao]
        DAO2[RadioMeasurementDao]
        DAO3[ConnectivityProbeDao]
        UM[UploadManager]
    end

    subgraph Services["Android Services"]
        RMS[RadioMeasurementService\nForeground Service]
        CPE[ConnectivityProbeEngine]
        UW[UploadWorker\nWorkManager]
        AW[AggregationWorker\nWorkManager]
    end

    subgraph Storage["Storage"]
        RDB[(Room Database)]
        EP[EncryptedPrefs\nContributor UUID]
    end

    UI --> H & S & Hi & M
    H --> UC1 & UC2
    S --> SM
    SM --> RMS
    SM --> CPE
    UC1 --> SM
    UC2 --> SM
    UC3 --> MR
    M --> MR
    RMS --> MR
    CPE --> MR
    MR --> DAO1 & DAO2 & DAO3
    DAO1 & DAO2 & DAO3 --> RDB
    UM --> UW
    UW --> RDB
    EP --> SM
```

### 10.1 Presentation Layer

- **HomeViewModel** — exposes live session status, start/stop actions, current signal level for status bar.
- **SurveyViewModel** — real-time display of RSRP, RSRQ, probe success/failure, probe latency during active session.
- **HistoryViewModel** — paginated list of past sessions with upload status.
- **MapViewModel** — fetches and renders aggregate data from the backend for local preview.

All ViewModels consume `StateFlow` from repositories and expose `UiState` sealed classes to Compose.

### 10.2 Domain Layer

- **StartSurveyUseCase / StopSurveyUseCase** — orchestrate session creation, service start/stop, and cleanup.
- **SurveySessionManager** — the central coordinator: creates session records, starts the foreground service and probe engine, manages pairing, enqueues upload on stop.

### 10.3 Data Layer

- **MeasurementRepository** — single source of truth for all measurement data. Wraps Room DAOs. Provides `Flow<List<RadioMeasurement>>` for reactive UI.
- **Room DAOs** — `SurveySessionDao`, `RadioMeasurementDao`, `ConnectivityProbeDao` with typed queries.
- **UploadManager** — builds `UploadWorker` requests with appropriate constraints and enqueues them via `WorkManager`.

### 10.4 Services Layer

- **RadioMeasurementService** — Android foreground service with `FOREGROUND_SERVICE_LOCATION` type (required Android 14+). Registers a `TelephonyCallback` for cell-info events. Falls back to 30-second coroutine timer.
- **ConnectivityProbeEngine** — coroutine-based probe runner; not a service, runs within the foreground service's coroutine scope.
- **UploadWorker** — `CoroutineWorker` that queries pending records, serialises, POSTs, marks as uploaded, retries with exponential backoff.
- **AggregationWorker** — optional on-device pre-aggregation for local preview map; not critical path.

---

## 11. Backend Architecture

The backend is a single FastAPI application structured in three tiers: routers, services, and repositories.

```
backend/
├── main.py                  # FastAPI app, lifespan, middleware
├── routers/
│   ├── ingest.py            # POST /api/v1/measurements/batch
│   ├── map.py               # GET /api/v1/map/aggregates
│   ├── health.py            # GET /health, GET /api/v1/status
│   └── diagnostics.py       # GET /api/v1/diagnostics (restricted)
├── services/
│   ├── validation.py        # ValidationService
│   ├── aggregation.py       # AggregationService
│   └── phantom_detector.py  # PhantomCoverageDetector
├── repositories/
│   ├── measurement_repo.py  # RadioMeasurement CRUD
│   ├── probe_repo.py        # ConnectivityProbe CRUD
│   ├── aggregate_repo.py    # GeographicAggregate CRUD
│   └── contributor_repo.py  # Contributor CRUD
├── models/
│   ├── db_models.py         # SQLAlchemy models
│   └── api_models.py        # Pydantic request/response schemas
├── tasks/
│   └── aggregate_task.py    # Background aggregation trigger
└── database.py              # SQLite engine, session factory
```

### 11.1 Router Responsibilities

| Router | Endpoints | Responsibility |
|---|---|---|
| `IngestRouter` | `POST /api/v1/measurements/batch` | Accept, authenticate, and enqueue measurement batches |
| `MapRouter` | `GET /api/v1/map/aggregates` | Serve GeoJSON aggregate data for dashboard |
| `HealthRouter` | `GET /health` | Liveness probe; used by connectivity probe server-health check |
| `DiagnosticsRouter` | `GET /api/v1/diagnostics` | Internal metrics; restricted to research tier |

### 11.2 Background Aggregation

After each successful batch ingestion, the ingest router triggers `AggregationService` asynchronously (via FastAPI `BackgroundTasks`). The aggregation service processes only the H3 cells touched by the new batch, minimising unnecessary recomputation.

---

## 12. Dashboard Architecture

### 12.1 Component Hierarchy

```
App
├── Layout
│   ├── Header (title, refresh indicator)
│   └── Sidebar (filters: operator, date range, status filter)
├── MapView
│   ├── LeafletMap
│   │   ├── H3HexLayer (GeoJSON layer, colour-coded by status)
│   │   └── HexDetailPopup (clicked hexagon statistics)
│   └── MapLegend
└── StatsPanel
    ├── SummaryMetrics (total cells, phantom count, good count)
    └── TopPhantomList (worst-offending cells)
```

### 12.2 Data Fetch Strategy — Polling

> [!NOTE]
> The dashboard uses **60-second polling** rather than WebSockets for the prototype. Rationale: aggregate data updates every few minutes at most; WebSocket connection management adds complexity for minimal benefit at this scale. If the system grows to real-time session monitoring, WebSockets should be reconsidered.

The `useAggregates` hook polls `GET /api/v1/map/aggregates` every 60 seconds using `setInterval`. It includes `If-None-Match` / ETag headers to avoid unnecessary payload transfers when data has not changed.

### 12.3 State Management

React `useState` and `useReducer` hooks are sufficient for prototype complexity. No Redux or Zustand is introduced. If filter state grows complex, `useReducer` with a typed action union is the upgrade path.

---

## 13. Database Architecture

### 13.1 Android Room Database Entities

| Entity | Key Fields |
|---|---|
| `SurveySession` | `session_id` (PK), `started_at`, `ended_at`, `upload_status` |
| `RadioMeasurement` | `measurement_id` (PK), `session_id` (FK), `h3_index_res9`, signal fields, `is_uploaded` |
| `ConnectivityProbe` | `probe_id` (PK), `session_id` (FK), `paired_measurement_id` (FK), probe timing fields, `is_uploaded` |

### 13.2 Backend SQLite Schema (Simplified)

| Table | Key Fields |
|---|---|
| `contributor` | `contributor_id` (PK), `status`, rate-limit counters |
| `radio_measurement` | `id` (PK), `measurement_id` (idempotency), `contributor_id`, signal fields, `h3_index_res9`, `validation_status` |
| `connectivity_probe` | `id` (PK), `probe_id`, `measurement_id` (FK), timing fields, `validation_status` |
| `geographic_aggregate` | `id` (PK), `h3_index`, `time_period`, stats, `phantom_coverage_status`, Beta posterior fields |
| `validation_event` | `id` (PK), `target_id`, `event_type`, status transition |

### 13.3 Entity Relationship Overview

```mermaid
erDiagram
    SurveySession ||--o{ RadioMeasurement : "contains"
    SurveySession ||--o{ ConnectivityProbe : "contains"
    RadioMeasurement ||--o{ ConnectivityProbe : "paired with"

    Contributor ||--o{ RadioMeasurement : "submits"
    Contributor ||--o{ ConnectivityProbe : "submits"

    RadioMeasurement }o--|| GeographicAggregate : "aggregated into"
    ConnectivityProbe }o--|| GeographicAggregate : "aggregated into"

    RadioMeasurement ||--o{ ValidationEvent : "has"
    ConnectivityProbe ||--o{ ValidationEvent : "has"
```

See `database-schema.md` for the full field-by-field specification.

---

## 14. Privacy and Security Design

### 14.1 Consent Flow

On first launch, the app displays a full-screen consent screen that explains:
- What data is collected (signal strength, connectivity probe results, coarsened location).
- What is NOT collected (IMEI, IMSI, raw GPS, browsing history).
- How data is used (academic research, public coverage map).
- How to delete your data (rotate UUID, contact form).

The user must tap **"I understand and consent"** before any measurement begins. Consent timestamp is stored locally.

### 14.2 Pseudonymous Contributor IDs

Each device generates a UUID v4 on first launch using `java.util.UUID.randomUUID()`. This UUID is:
- Stored in `EncryptedSharedPreferences` (Android Keystore-backed).
- **Never linked to any device identifier** (no IMEI, IMSI, phone number, Google Account).
- Rotatable by the user at any time from Settings. Rotation generates a new UUID; the old UUID's data is retained server-side but can no longer be linked to the device.
- Used as the `contributor_id` for all backend submissions.

### 14.3 Location Coarsening

> [!IMPORTANT]
> Raw GPS coordinates are **never uploaded**. Location coarsening happens on-device before any data leaves the phone.

The process:
1. `FusedLocationProviderClient` returns a lat/lon fix.
2. The fix is immediately converted to an H3 resolution-9 cell index (~174m hexagon edge length).
3. The raw lat/lon is discarded from memory.
4. Only the H3 cell index is stored in Room and uploaded.

**Trade-off analysis**: H3 resolution 9 provides ~174m precision. This is sufficient to distinguish coverage quality between different buildings on a campus (buildings are typically 20–100m apart), while making it impossible to infer the exact path a user walked. Resolution 10 (~66m) would increase precision but risk exposing fine-grained movement patterns.

### 14.4 No IMEI / IMSI Collection

The app does not call `TelephonyManager.getImei()`, `getSubscriberId()`, `getDeviceId()`, or `getSimSerialNumber()`. These APIs require `READ_PHONE_STATE` with `PRIVILEGED_PHONE_STATE` on modern Android and are not needed for signal measurement.

`operator_mcc_mnc` (Mobile Country Code + Network Code) is collected as it identifies the carrier network, not the individual subscriber.

### 14.5 Minimum-Sample Publication Thresholds

A `GeographicAggregate` is marked `meets_publication_threshold = 1` only when:
- `total_observations ≥ 5`
- `distinct_contributors ≥ 3`

The public dashboard only renders hexagons where `meets_publication_threshold = 1`. This prevents a single contributor's route from being reconstructed via sparse hexagon data.

### 14.6 Data Retention Policy

| Tier | Retention |
|---|---|
| Device (uploaded records) | Purged 7 days after `is_uploaded = 1` |
| Device (pending records) | Retained until uploaded |
| Backend raw measurements | 90 days (research tier); auto-deleted after |
| Backend aggregates | Permanent (no PII, public data) |
| Contributor records | Deleted on user request; UUID rotation severs linkage |

### 14.7 Access Control Tiers

| Tier | Data Access | Authorisation |
|---|---|---|
| **Public** | Aggregate map (threshold-filtered), phantom status, CI bounds | None required |
| **Research** | Raw measurements, probe details, contributor metadata (anonymised) | API key, developer/internal access only |
| **Admin** | Flagged/quarantined records, validation events, contributor status | Server-local access only |

---

## 15. Battery Management Design

### 15.1 Foreground Survey Session Architecture

The survey session runs as a **foreground service** with a persistent notification. This is deliberate:
- Android guarantees foreground services CPU access and prevents them from being killed by the system.
- The user is always aware a measurement session is active.
- Foreground services are the only reliable way to run TelephonyCallback on Android 10+.

> [!WARNING]
> On Android 14+, foreground services that use location must declare `android:foregroundServiceType="location"` in the manifest. Failure to do so causes a `SecurityException` at runtime.

### 15.2 Wake-Lock Policy

The foreground service acquires a `PARTIAL_WAKE_LOCK` only during active probe execution (~2–5 seconds per probe). It is released immediately after. The service does NOT hold a continuous wake-lock between probes.

### 15.3 Sensor Sampling Strategy

| Trigger | Mechanism | Frequency |
|---|---|---|
| Cell change event | `TelephonyCallback.onCellInfoChanged()` | Event-driven, ~1–10/hour typical |
| Fallback timer | Coroutine `delay(30_000)` in service scope | Every 30 seconds |
| Connectivity probe | Coroutine timer | Every 60 seconds |

This is **not** continuous polling. The service is idle between events and timer firings.

### 15.4 Connectivity Probe Budget

Each probe:
- Downloads ~1KB of payload.
- Takes 50–500ms in good conditions.
- Consumes negligible data (~2KB including headers).
- At 60-second intervals over 30 minutes: 30 probes × ~2KB = ~60KB of probe data per session.

Total estimated session data upload: ≤ 2 MB including radio measurement records.

### 15.5 WorkManager Upload Constraints

```kotlin
val constraints = Constraints.Builder()
    .setRequiredNetworkType(NetworkType.CONNECTED)
    .build()
```

Upload workers do NOT require charging — uploads should complete promptly when network is available. Requiring charging would cause unacceptable upload delays on campus.

### 15.6 Battery Saver Mode

When `PowerManager.isPowerSaveMode()` returns `true`:
- Probe interval increases from 60 seconds to 180 seconds.
- Cell-info timer increases from 30 seconds to 90 seconds.
- Pending uploads are deferred (WorkManager respects battery saver automatically).
- The session notification is updated to indicate "reduced measurement rate — battery saver active".

The app queries `isPowerSaveMode()` on each probe cycle. No `BroadcastReceiver` is required.

---

## 16. Android API Feasibility — Critical Analysis

> [!IMPORTANT]
> The API availability claims in this section are based on documented Android platform specifications. Actual availability on physical hardware must be verified empirically in **Milestone 0 (Technical Feasibility Spike)** before full implementation. Update this section with real test device findings from `docs/m0-feasibility-report.md`.
>
> This section is essential reading before implementing any radio measurement code. Android's telephony APIs are complex, heavily OEM-modified, and have significant version-specific behaviour. Plan for graceful degradation throughout.

### 16.1 `TelephonyManager.getAllCellInfo()`

- Requires `ACCESS_FINE_LOCATION` permission on **Android 9 (API 28)+**.
- May return **cached results** — the platform rate-limits calls and may not query the modem on every call.
- Use `requestCellInfoUpdate()` (Android 9+) to request a fresh modem query; results are delivered asynchronously via callback.
- Returns a `List<CellInfo>` that may contain multiple cells (serving + neighbours). Filter for `isRegistered == true` to identify the serving cell.
- Returns `null` or empty list on many OEM devices in certain states. Always null-check.

### 16.2 LTE Signal Metrics

| Metric | API | Range | Unavailable Sentinel |
|---|---|---|---|
| RSRP | `CellSignalStrengthLte.getRsrp()` | −140 to −44 dBm | `Integer.MAX_VALUE` |
| RSRQ | `CellSignalStrengthLte.getRsrq()` | −20 to −3 dB | `Integer.MAX_VALUE` |
| RS-SNR | `CellSignalStrengthLte.getRssnr()` | −200 to 300 (tenths of dB) | `Integer.MAX_VALUE` |
| CQI | `CellSignalStrengthLte.getCqi()` | 0–15 | `Integer.MAX_VALUE` |

> [!NOTE]
> True SINR (Signal-to-Interference-plus-Noise Ratio) is **not directly exposed** by Android. `getRssnr()` returns RS-SNR (Reference Signal SNR), which is a related but distinct metric. Store it as `rssnr_db` and document the distinction clearly. Do not label it as "SINR" in the UI.

Always check for `Integer.MAX_VALUE` before storing or displaying any value. Store as `null` in Room when unavailable.

### 16.3 5G NR Signal Metrics

- Available via `CellInfoNr` (Android 11, API 30+).
- Signal object: `CellSignalStrengthNr`.

| Metric | API | Notes |
|---|---|---|
| SS-RSRP | `getSsRsrp()` | dBm, range −156 to −31 |
| SS-RSRQ | `getSsRsrq()` | dB, range −43 to 20 |
| SS-SINR | `getSsSinr()` | dB, range −23 to 40 |

All return `Integer.MAX_VALUE` when unavailable. NSA (Non-Standalone) 5G anchored to LTE may appear as LTE with a secondary 5G NR carrier — handling this correctly requires checking `NrState` from `ServiceState`.

### 16.4 `PhoneStateListener` vs `TelephonyCallback`

- `PhoneStateListener` is **deprecated** as of Android 12 (API 31).
- Use `TelephonyCallback` with `TelephonyManager.registerTelephonyCallback()` on Android 12+.
- For backward compatibility with Android 9–11, maintain both code paths or use the compatibility shim.

```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    telephonyManager.registerTelephonyCallback(executor, telephonyCallback)
} else {
    @Suppress("DEPRECATION")
    telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_CELL_INFO)
}
```

### 16.5 `requestCellInfoUpdate()`

- Android 9 (API 28)+.
- Triggers an asynchronous fresh modem query.
- Callback delivers updated `List<CellInfo>`.
- Some OEMs ignore this call or return cached data anyway.
- Always implement the timeout fallback (use `getAllCellInfo()` if the callback does not fire within 2 seconds).

### 16.6 Permissions Required

| Permission | Required For | Granted At |
|---|---|---|
| `ACCESS_FINE_LOCATION` | `getAllCellInfo()`, `requestCellInfoUpdate()` on API 28+ | Runtime |
| `READ_PHONE_STATE` | Some telephony APIs; `TelephonyCallback` registration | Runtime |
| `FOREGROUND_SERVICE` | Foreground service declaration | Install time |
| `FOREGROUND_SERVICE_LOCATION` | Foreground service using location on API 34+ | Install time (declared in manifest) |

### 16.7 Foreground Service Type (Android 14+)

On Android 14 (API 34)+, the manifest must explicitly declare:
```xml
<service
    android:name=".RadioMeasurementService"
    android:foregroundServiceType="location" />
```

Starting a foreground service without the matching type after API 34 throws a `SecurityException`.

### 16.8 WorkManager Suitability

WorkManager is **not** suitable for real-time measurement. It is used only for:
- Deferred batch upload of completed measurements.
- Post-session cleanup and local aggregation.

Minimum execution delay is typically 15 minutes in constrained conditions. This is acceptable for upload, not for sampling.

### 16.9 Battery and Power APIs

- `BatteryManager.isCharging()` — check charging state.
- `PowerManager.isPowerSaveMode()` — check battery saver mode.
- `PowerManager.isDeviceIdleMode()` — Doze mode detection (foreground services are exempt from Doze, but good to know).

### 16.10 Location API

- Use `FusedLocationProviderClient` with `Priority.PRIORITY_BALANCED_POWER_ACCURACY`.
- `ACCESS_FINE_LOCATION` is required (despite "balanced" in the name).
- Use `getLastLocation()` for most probes (low-power, may be a few minutes stale).
- Use `getCurrentLocation()` with timeout only at session start and end.
- **Never** request `PRIORITY_HIGH_ACCURACY` continuously — this keeps GPS active and drains battery rapidly.

### 16.11 OEM and Carrier Variability

> [!CAUTION]
> Android's telephony APIs are among the most heavily OEM-modified in the entire SDK. Behaviour that works correctly on a Pixel device may silently fail, return garbage, or crash on Samsung, OnePlus, or Xiaomi devices.

- Some OEMs always return `Integer.MAX_VALUE` for RSRQ even when the modem has valid data.
- Some carriers push carrier config (`CarrierConfig`) that changes which cells are reported.
- 5G availability varies dramatically by device, carrier, and geographic region.
- **Always handle `Integer.MAX_VALUE` and null; never assume a field is populated.**

### 16.12 What Is NOT Available

Do not design features that assume access to:
- Network attach/detach events (not exposed).
- Cell handover events (not exposed).
- Raw IQ samples or PHY-layer data (carrier-restricted).
- Carrier-side performance data (requires carrier partnership).
- Per-flow RSRP correlation (the kernel does not expose this).

---

## 17. Limitations and Assumptions

| Limitation | Impact | Mitigation |
|---|---|---|
| **OEM fragmentation** | Signal fields may be unavailable on many devices | Graceful null handling; log per-device availability; normalise what's available |
| **Limited 5G NR on campus** | 5G measurements may be sparse or absent | System works with LTE data; 5G treated as optional enhancement |
| **Single-contributor bias** | A single motivated contributor can skew results for a cell | Minimum 3-contributor threshold before publication |
| **SQLite concurrency limits** | SQLite supports only one writer at a time; at high ingestion rates this becomes a bottleneck | Acceptable at prototype scale; PostgreSQL migration path documented |
| **No ground truth for phantom-coverage validation** | We cannot objectively verify that our classification is correct | Rule-based heuristics with explicit uncertainty (CI bounds); publish evidence for human review |
| **Campus-scale coverage only** | Conclusions only valid for the measured campus | Clearly scoped in all documentation |
| **Probe server as single point of failure** | If the probe server is down, all connectivity probes fail — but this is not phantom coverage | Server health check endpoint; `ENDPOINT_UNREACHABLE` status prevents false phantom classification |
| **Clock drift** | Device timestamps may drift or be incorrect | Accept measurements within ±24h; server receive time recorded separately |

---

## 18. Future Extension Points

The architecture is designed to accommodate the following without requiring a rewrite:

1. **Gaussian-Process Spatial Inference** — Replace rule-based phantom detection with a GP model that interpolates coverage probability across unsampled H3 cells. Requires sufficient data density (>500 observations per campus area) and Python GP library integration (GPyTorch or GPflow).

2. **Play Integrity API Attestation** — Add device attestation to the upload endpoint to filter out spoofed measurements from emulators or modified apps. Requires Play Integrity API integration on the backend.

3. **Operator Comparison Dashboards** — Add `operator_mcc_mnc` as a filter dimension on the dashboard to compare coverage quality across carriers at the same location.

4. **PostgreSQL + PostGIS Migration** — The repository layer is abstracted behind interfaces. Swapping SQLite for PostgreSQL requires only changing the database engine configuration and enabling PostGIS. Spatial proximity queries and `ST_DWithin` radius filters become available.

5. **OpenCelliD Integration** — Ingest OpenCelliD's open crowdsourced cell location database to provide a coverage baseline and cell-tower location reference, improving H3 aggregation accuracy.

6. **Multi-Campus Deployment** — Add campus/site scoping to aggregates, enabling a single backend instance to serve multiple universities with isolated data views.

7. **Automated Operator Fault Ticket Generation** — When phantom coverage is confirmed with sufficient evidence (>50 observations, >10 contributors, >14-day persistence), generate a structured fault report for submission to the operator's NOC.
