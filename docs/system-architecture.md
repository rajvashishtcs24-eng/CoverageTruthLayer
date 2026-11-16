# Coverage Truth Layer — System Architecture

> [!NOTE]
> This document provides container-level and component-level architecture diagrams for the Coverage Truth Layer system. It is intended to be read alongside `phase1-architecture.md` (which provides narrative context) and `database-schema.md` (which provides field-level schema detail).

---

## Table of Contents

1. [System Context Diagram](#1-system-context-diagram)
2. [Container-Level Architecture](#2-container-level-architecture)
3. [Component-Level Architecture](#3-component-level-architecture)
4. [Measurement Data Flow](#4-measurement-data-flow)
5. [Offline Synchronisation Flow](#5-offline-synchronisation-flow)
6. [Phantom-Coverage Detection Flow](#6-phantom-coverage-detection-flow)

---

## 1. System Context Diagram

This diagram shows the Coverage Truth Layer system in the context of its external actors and dependencies.

```mermaid
flowchart TD
    subgraph Devices["📱 Android Devices — Contributors"]
        D1[Device A]
        D2[Device B]
        D3[Device C ...]
    end

    subgraph External["External Dependencies"]
        GPS[Google Play Services\nFused Location Provider]
        H3LIB[H3 Library\nUber — JVM / Python]
        PROBE[Measurement Probe Endpoint\nControlled HTTPS server\nused as probe target]
    end

    subgraph Core["Coverage Truth Layer System"]
        API[FastAPI Backend\nIngestion · Validation · Aggregation]
        DB[(SQLite Database\nMeasurements · Aggregates)]
        PROC[Processing Engine\nAggregation · Phantom Detection]
        DASH[React Dashboard\nLeaflet Map · H3 Overlay]
    end

    subgraph Consumers["Consumers"]
        USER[Campus Users\nPublic Map Viewer]
        RESEARCHER[Research Team\nInternal Analysis]
    end

    D1 & D2 & D3 -->|GPS fix for H3 coarsening| GPS
    D1 & D2 & D3 -->|H3 resolution-9 coarsening on-device| H3LIB
    D1 & D2 & D3 -->|Connectivity probe DNS·TCP·TLS·HTTPS| PROBE
    D1 & D2 & D3 -->|POST /api/v1/measurements/batch\nJSON over HTTPS| API
    API -->|read/write| DB
    PROC -->|read/write| DB
    API -->|triggers after ingestion| PROC
    DASH -->|GET /api/v1/map/aggregates\n60-second polling| API
    USER -->|browse| DASH
    RESEARCHER -->|browse + internal API| DASH
    PROBE -->|GET /health\nserver health check| API
```

---

## 2. Container-Level Architecture

Four containers make up the system. Each runs independently and communicates over well-defined interfaces.

```mermaid
flowchart LR
    subgraph AndroidApp["📱 Android App\nKotlin · Jetpack Compose · Room · WorkManager"]
        direction TB
        APP_UI[Compose UI]
        APP_SVC[Foreground Service\nRadioMeasurementService]
        APP_PROBE[ConnectivityProbeEngine]
        APP_DB[(Room SQLite\nLocal Buffer)]
        APP_WM[WorkManager\nUploadWorker]
    end

    subgraph FastAPIBackend["🖥️ FastAPI Backend\nPython · FastAPI · SQLAlchemy · h3-py"]
        direction TB
        BE_INGEST[Ingest Router]
        BE_VAL[Validation Service]
        BE_AGG[Aggregation Service]
        BE_PHANTOM[Phantom Coverage Detector]
        BE_MAP[Map Router]
    end

    subgraph SQLiteDB["🗄️ SQLite Database\nSingle-file · Zero infrastructure"]
        direction TB
        DB_RADIO[radio_measurement]
        DB_PROBE[connectivity_probe]
        DB_AGG[geographic_aggregate]
        DB_CONTRIB[contributor]
        DB_VALEV[validation_event]
    end

    subgraph ReactDashboard["🌐 React Dashboard\nReact · TypeScript · Leaflet · h3-js"]
        direction TB
        DASH_MAP[Leaflet Map\nH3 Hex Layer]
        DASH_FILTER[Filter Sidebar\nOperator · Date · Status]
        DASH_DETAIL[Detail Popup\nEvidence Explanation]
    end

    APP_SVC --> APP_DB
    APP_PROBE --> APP_DB
    APP_DB --> APP_WM
    APP_WM -->|"POST /api/v1/measurements/batch\n(JSON over HTTPS)\nbatch of RadioMeasurements + ConnectivityProbes"| BE_INGEST

    BE_INGEST --> BE_VAL
    BE_VAL --> SQLiteDB
    BE_INGEST -->|async trigger| BE_AGG
    BE_AGG --> DB_AGG
    BE_PHANTOM --> DB_AGG
    BE_AGG --> BE_PHANTOM

    BE_MAP -->|reads| DB_AGG
    ReactDashboard -->|"GET /api/v1/map/aggregates\n(GeoJSON over HTTPS)\n60-second polling"| BE_MAP
```

---

## 3. Component-Level Architecture

### 3.1 Android App Components

```mermaid
flowchart TD
    subgraph ViewModels["ViewModels — Presentation Layer"]
        HVM[HomeViewModel]
        SVM[SurveyViewModel]
        HIVM[HistoryViewModel]
        MVM[MapViewModel]
    end

    subgraph Domain["Domain Layer"]
        SSM[SurveySessionManager]
        UC1[StartSurveyUseCase]
        UC2[StopSurveyUseCase]
        UC3[GetSessionHistoryUseCase]
    end

    subgraph DataLayer["Data Layer"]
        REPO[MeasurementRepository]
        DAO_S[SurveySessionDao]
        DAO_R[RadioMeasurementDao]
        DAO_P[ConnectivityProbeDao]
        UM[UploadManager]
        UQ[UploadQueue\nRoom entity]
    end

    subgraph Services["Android Services Layer"]
        RMS[RadioMeasurementService\nForeground Service\nFOREGROUND_SERVICE_LOCATION]
        CPE[ConnectivityProbeEngine\nCoroutine-based]
        UW[UploadWorker\nWorkManager CoroutineWorker]
        AW[AggregationWorker\nWorkManager — optional]
    end

    subgraph Storage["Storage"]
        RROOM[(Room Database)]
        EPREFS[EncryptedSharedPreferences\nContributor UUID]
    end

    HVM --> UC1 & UC2
    SVM --> SSM
    HIVM --> UC3
    MVM --> REPO
    UC1 --> SSM
    UC2 --> SSM
    UC3 --> REPO
    SSM --> RMS
    SSM --> CPE
    SSM --> EPREFS
    RMS --> REPO
    CPE --> REPO
    REPO --> DAO_S & DAO_R & DAO_P
    DAO_S & DAO_R & DAO_P --> RROOM
    REPO --> UQ
    UQ --> RROOM
    UM --> UW
    UW --> RROOM
    AW --> RROOM
```

### 3.2 Backend Components

```mermaid
flowchart TD
    subgraph Routers["FastAPI Routers"]
        IR[IngestRouter\nPOST /api/v1/measurements/batch]
        MR[MapRouter\nGET /api/v1/map/aggregates]
        HR[HealthRouter\nGET /health]
        DR[DiagnosticsRouter\nGET /api/v1/diagnostics]
    end

    subgraph Services["Service Layer"]
        VS[ValidationService\nDudup · Timestamp · Signal · Rate-limit]
        AS[AggregationService\nH3 aggregation · Beta-Binomial]
        PD[PhantomCoverageDetector\nRule-based classification]
    end

    subgraph Repositories["Repository Layer"]
        RR[MeasurementRepository]
        PR[ProbeRepository]
        AR[AggregateRepository]
        CR[ContributorRepository]
    end

    subgraph DB["SQLite via SQLAlchemy"]
        T1[radio_measurement]
        T2[connectivity_probe]
        T3[geographic_aggregate]
        T4[contributor]
        T5[validation_event]
    end

    IR --> VS
    IR --> CR
    VS --> RR & PR
    VS --> T5
    IR -->|BackgroundTasks| AS
    AS --> AR
    AS --> PD
    PD --> AR
    MR --> AR
    HR --> DB
    DR --> DB
    RR --> T1
    PR --> T2
    AR --> T3
    CR --> T4
```

---

## 4. Measurement Data Flow

This sequence diagram traces a single measurement cycle from user action to backend storage.

```mermaid
sequenceDiagram
    actor User
    participant App as Android App
    participant SSM as SurveySessionManager
    participant RMS as RadioMeasurementService
    participant TM as TelephonyManager
    participant CPE as ConnectivityProbeEngine
    participant PE as Probe Endpoint
    participant Room as Room DB
    participant WM as WorkManager
    participant BE as FastAPI Backend

    User->>App: Tap "Start Survey"
    App->>SSM: startSession()
    SSM->>Room: insert SurveySession(PENDING)
    SSM->>RMS: startForegroundService()
    Note over RMS: Shows persistent notification
    RMS->>TM: registerTelephonyCallback(CellInfoCallback)
    RMS->>RMS: start 30s coroutine timer

    loop Every cell-change event OR 30s timer
        TM-->>RMS: onCellInfoChanged(cellInfoList)
        RMS->>TM: requestCellInfoUpdate()
        TM-->>RMS: fresh CellInfo
        Note over RMS: Extract RSRP, RSRQ, RSSNR (LTE)<br/>or SS-RSRP, SS-RSRQ, SS-SINR (NR)<br/>Coarsen GPS → H3 res-9
        RMS->>Room: insert RadioMeasurement(is_uploaded=0)
    end

    loop Every 60 seconds
        CPE->>PE: DNS lookup (hostname resolution)
        PE-->>CPE: DNS response (or timeout)
        CPE->>PE: TCP connect :443
        PE-->>CPE: TCP SYN-ACK (or timeout)
        CPE->>PE: TLS ClientHello
        PE-->>CPE: TLS handshake complete (or error)
        CPE->>PE: HTTP GET /probe
        PE-->>CPE: HTTP 200 + 1KB payload
        Note over CPE: Record dns_ms, tcp_ms, tls_ms,<br/>http_ms, transfer_bytes, success, failure_stage
        CPE->>PE: GET /health
        PE-->>CPE: {"status": "HEALTHY"}
        CPE->>Room: query nearest RadioMeasurement (within 5s)
        Room-->>CPE: RadioMeasurement or null
        CPE->>Room: insert ConnectivityProbe(paired_measurement_id, is_uploaded=0)
    end

    User->>App: Tap "Stop Survey"
    App->>SSM: stopSession()
    SSM->>RMS: stopForegroundService()
    SSM->>Room: update SurveySession(ended_at, measurement_count)
    SSM->>WM: enqueueUploadWorker(requiresNetwork=true)

    WM->>WM: await network connectivity
    WM->>Room: query RadioMeasurements WHERE is_uploaded=0 LIMIT 100
    Room-->>WM: batch of records
    WM->>BE: POST /api/v1/measurements/batch (JSON, contributor_id header)
    BE-->>WM: HTTP 200 {accepted: N, rejected: M}
    WM->>Room: UPDATE is_uploaded=1 for accepted records
    WM->>Room: log rejected records with reason
```

---

## 5. Offline Synchronisation Flow

This diagram shows how measurements are safely buffered and eventually uploaded when connectivity is restored.

```mermaid
flowchart TD
    START([Device collects measurement])
    STORE[Write to Room DB\nis_uploaded = 0]
    CHECK_NET{Network\navailable?}
    BUFFER[Measurement remains\nbuffered in Room DB]
    WM_WAIT[WorkManager monitors\nnetwork state]
    WM_FIRE[WorkManager fires\nUploadWorker]
    BATCH[Fetch batch of\npending records\nLIMIT 100]
    POST[POST /api/v1/measurements/batch\nto FastAPI backend]
    RESP{Response?}
    MARK_UP[Mark records\nis_uploaded = 1]
    RETRY[WorkManager retries\nwith exponential backoff\nmax 3 attempts]
    FAIL_LOG[Log permanent failure\nmark is_uploaded = -1]
    CLEANUP[Cleanup task:\nDelete records where\nis_uploaded = 1\nAND uploaded > 7 days ago]

    START --> STORE
    STORE --> CHECK_NET
    CHECK_NET -->|Yes| WM_FIRE
    CHECK_NET -->|No| BUFFER
    BUFFER --> WM_WAIT
    WM_WAIT -->|Network restored| WM_FIRE
    WM_FIRE --> BATCH
    BATCH --> POST
    POST --> RESP
    RESP -->|HTTP 200| MARK_UP
    RESP -->|HTTP 4xx / 5xx / timeout| RETRY
    RETRY -->|Attempts exhausted| FAIL_LOG
    MARK_UP --> CLEANUP
    CLEANUP --> START
```

---

## 6. Phantom-Coverage Detection Flow

This flowchart defines the complete rule-based phantom-coverage classification pipeline applied to each `GeographicAggregate`.

> [!IMPORTANT]
> Every classification result includes a `phantom_evidence_json` blob explaining: the radio readings used, probe counts, failure stage breakdown, observation period, and the specific rule that fired. This explanation is surfaced in the dashboard detail panel.

```mermaid
flowchart TD
    START([GeographicAggregate record])

    THRESH{Evidence threshold met?\ntotal_observations ≥ 5\nAND distinct_contributors ≥ 3}
    INSUF[🔘 INSUFFICIENT_EVIDENCE\nNot enough data to classify]

    SERVER{Server health check:\nprobe endpoint reachable?}
    UNREACHABLE[🔴 ENDPOINT_UNREACHABLE\nMeasurement server down —\nnot phantom coverage]

    SIGCHECK{Signal strength\nfor technology?}

    LTE_WEAK{LTE: RSRP < -95 dBm?}
    NR_WEAK{5G NR: SS-RSRP < -95 dBm?}
    WEAK[🟡 EXPECTED_POOR_COVERAGE\nWeak signal explains poor probes]

    SUCCESS_HIGH{Success rate ≥ 0.8?}
    GOOD[🟢 GOOD_COVERAGE\nStrong signal + reliable probes]

    SUCCESS_MID{0.5 ≤ success rate < 0.8?}
    LATENCY_HIGH{p95 latency > 2000ms\nAND success rate ≥ 0.5?}
    CONGESTED[🟠 CONGESTED_COVERAGE\nStrong signal + high latency\nsuggests RAN/backhaul congestion]
    DEGRADED[🟡 DEGRADED_COVERAGE\nStrong signal + moderate failures\nneeds monitoring]

    PHANTOM[🔴 SUSPECTED_PHANTOM_COVERAGE\nStrong signal + success rate < 0.5\nPhantom coverage pattern detected]

    START --> THRESH
    THRESH -->|No| INSUF
    THRESH -->|Yes| SERVER
    SERVER -->|Unreachable| UNREACHABLE
    SERVER -->|Healthy or Degraded| SIGCHECK

    SIGCHECK -->|LTE| LTE_WEAK
    SIGCHECK -->|5G NR| NR_WEAK

    LTE_WEAK -->|Yes — RSRP < -95 dBm| WEAK
    LTE_WEAK -->|No — RSRP ≥ -95 dBm| SUCCESS_HIGH
    NR_WEAK -->|Yes — SS-RSRP < -95 dBm| WEAK
    NR_WEAK -->|No — SS-RSRP ≥ -95 dBm| SUCCESS_HIGH

    SUCCESS_HIGH -->|Yes ≥ 0.8| GOOD
    SUCCESS_HIGH -->|No| SUCCESS_MID
    SUCCESS_MID -->|Yes 0.5–0.8| LATENCY_HIGH
    SUCCESS_MID -->|No < 0.5| PHANTOM
    LATENCY_HIGH -->|Yes high latency| CONGESTED
    LATENCY_HIGH -->|No normal latency| DEGRADED
```

### 6.1 Classification Thresholds Reference

| Status | Signal Condition | Success Rate | Additional Condition |
|---|---|---|---|
| `INSUFFICIENT_EVIDENCE` | Any | Any | obs < 5 OR contributors < 3 |
| `ENDPOINT_UNREACHABLE` | Any | N/A | Probe server unreachable |
| `EXPECTED_POOR_COVERAGE` | LTE RSRP < −95 dBm OR NR SS-RSRP < −95 dBm | Any | — |
| `GOOD_COVERAGE` | Strong | ≥ 0.8 | — |
| `CONGESTED_COVERAGE` | Strong | 0.5 – 0.79 | p95 latency > 2000ms |
| `DEGRADED_COVERAGE` | Strong | 0.5 – 0.79 | p95 latency ≤ 2000ms |
| `SUSPECTED_PHANTOM_COVERAGE` | Strong | < 0.5 | — |

### 6.2 Evidence Explanation Format

Each classification writes a `phantom_evidence_json` blob with the following structure:

```json
{
  "rule_triggered": "SUSPECTED_PHANTOM_COVERAGE",
  "observation_period": "2026-11-01 to 2026-11-16",
  "total_observations": 23,
  "distinct_contributors": 5,
  "median_rsrp_dbm": -78.4,
  "network_type": "LTE",
  "signal_assessment": "STRONG (≥ -95 dBm threshold)",
  "probe_success_rate": 0.17,
  "total_probes": 23,
  "successful_probes": 4,
  "failed_probes": 19,
  "failure_stage_breakdown": {
    "DNS": 0,
    "TCP": 2,
    "TLS": 1,
    "HTTP": 14,
    "TRANSFER": 2
  },
  "p95_latency_ms": 8420,
  "server_health_at_classification": "HEALTHY",
  "beta_ci_lower_95": 0.08,
  "beta_ci_upper_95": 0.33,
  "human_summary": "Strong LTE signal (median RSRP −78 dBm) but only 17% of probes succeeded over 23 observations from 5 contributors. HTTP-layer failures dominate. Server was healthy. This pattern is consistent with phantom coverage."
}
```
