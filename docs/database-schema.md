# Coverage Truth Layer — Database Schema

> [!IMPORTANT]
> This document defines the full field-level schema for both the **Android Room database** (device-side) and the **backend SQLite database** (server-side). All privacy classifications are assigned per field. Schema changes must be reviewed for privacy impact before deployment.

---

## Table of Contents

1. [Privacy Classification Levels](#1-privacy-classification-levels)
2. [Android Room Database Schema](#2-android-room-database-schema)
   - [SurveySession](#21-surveysession)
   - [RadioMeasurement (Device)](#22-radiomeasurement-device)
   - [ConnectivityProbe (Device)](#23-connectivityprobe-device)
3. [Backend SQLite Schema](#3-backend-sqlite-schema)
   - [Contributor](#31-contributor)
   - [RadioMeasurement (Backend)](#32-radiomeasurement-backend)
   - [ConnectivityProbe (Backend)](#33-connectivityprobe-backend)
   - [GeographicAggregate](#34-geographicaggregate)
   - [ValidationEvent](#35-validationevent)
4. [Entity Relationship Diagram](#4-entity-relationship-diagram)
5. [Index Recommendations](#5-index-recommendations)
6. [Data Retention Policy](#6-data-retention-policy)

---

## 1. Privacy Classification Levels

| Classification | Meaning | Examples |
|---|---|---|
| **PUBLIC** | Safe to publish on the public dashboard; no PII risk | Aggregate success rates, phantom status, CI bounds |
| **INTERNAL** | Accessible to the research team; not published publicly | Session metadata, raw signal values, contributor UUID |
| **SENSITIVE** | Requires specific justification to access; heightened care | Contributor status flags, validation reasons |
| **RESTRICTED** | Never uploaded from device; never stored on server | Cell ID, Tracking Area Code (TAC) |

---

## 2. Android Room Database Schema

The Room database is a local SQLite database on the Android device. It acts as the durable offline buffer for all measurements before upload.

### 2.1 SurveySession

**Purpose**: Represents a single bounded measurement session initiated by the user.

**Room entity name**: `SurveySession`  
**Table name**: `survey_session`

| Field Name | Data Type | Purpose | Nullable | Units / Format | Privacy Classification |
|---|---|---|---|---|---|
| `session_id` | TEXT | Primary key; UUID v4 generated on session start | NOT NULL | UUID v4 string | INTERNAL |
| `started_at` | INTEGER | Epoch timestamp when user tapped "Start Survey" | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `ended_at` | INTEGER | Epoch timestamp when user tapped "Stop Survey"; null if session still active | Nullable | Milliseconds since Unix epoch | INTERNAL |
| `operator_name` | TEXT | Human-readable carrier name from `TelephonyManager.getNetworkOperatorName()` | Nullable | String, e.g. "AT&T" | INTERNAL |
| `device_model` | TEXT | Device model from `Build.MODEL`; used for OEM fragmentation analysis | NOT NULL | String, e.g. "Pixel 8" | INTERNAL |
| `android_version` | INTEGER | Android API level from `Build.VERSION.SDK_INT` | NOT NULL | Integer, e.g. 34 | INTERNAL |
| `measurement_count` | INTEGER | Total number of `RadioMeasurement` records linked to this session; updated on stop | NOT NULL | Count | INTERNAL |
| `upload_status` | TEXT | Upload lifecycle state | NOT NULL | Enum: `PENDING` / `PARTIAL` / `UPLOADED` | INTERNAL |
| `notes` | TEXT | Optional free-text notes entered by the user (e.g. "library basement") | Nullable | String | INTERNAL |

**Upload status lifecycle**:
- `PENDING` — no records uploaded yet.
- `PARTIAL` — some records uploaded; upload worker still processing or was interrupted.
- `UPLOADED` — all records for this session have been accepted by the backend.

---

### 2.2 RadioMeasurement (Device)

**Purpose**: A single snapshot of cellular radio signal metrics at a point in time, coarsened to H3 resolution 9 on-device.

**Room entity name**: `RadioMeasurement`  
**Table name**: `radio_measurement`

| Field Name | Data Type | Purpose | Nullable | Units / Format | Privacy Classification |
|---|---|---|---|---|---|
| `measurement_id` | TEXT | Primary key; UUID v4 generated at collection time; used as idempotency key on backend | NOT NULL | UUID v4 string | INTERNAL |
| `session_id` | TEXT | Foreign key → `SurveySession.session_id` | NOT NULL | UUID v4 string | INTERNAL |
| `timestamp_ms` | INTEGER | Device clock time when measurement was taken | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `network_type` | TEXT | Radio access technology of the serving cell | NOT NULL | Enum: `LTE` / `NR` / `WCDMA` / `EDGE` / `UNKNOWN` | INTERNAL |
| `operator_name` | TEXT | Carrier name from `TelephonyManager.getNetworkOperatorName()` | Nullable | String | INTERNAL |
| `operator_mcc_mnc` | TEXT | Mobile Country Code + Mobile Network Code; identifies carrier network | Nullable | String, e.g. "310260" | INTERNAL |
| `rsrp_dbm` | INTEGER | LTE Reference Signal Received Power | Nullable | dBm, range −140 to −44; `null` when unavailable or non-LTE | INTERNAL |
| `rsrq_db` | INTEGER | LTE Reference Signal Received Quality | Nullable | dB, range −20 to −3; `null` when unavailable | INTERNAL |
| `rssnr_db` | INTEGER | LTE Reference Signal Signal-to-Noise Ratio (proxy for SINR; not true SINR) | Nullable | dB (tenths); `null` when unavailable | INTERNAL |
| `ss_rsrp_dbm` | INTEGER | 5G NR Synchronisation Signal RSRP | Nullable | dBm, range −156 to −31; `null` when unavailable or non-NR; Android 11+ | INTERNAL |
| `ss_rsrq_db` | INTEGER | 5G NR Synchronisation Signal RSRQ | Nullable | dB, range −43 to 20; `null` when unavailable | INTERNAL |
| `ss_sinr_db` | INTEGER | 5G NR Synchronisation Signal SINR | Nullable | dB, range −23 to 40; `null` when unavailable | INTERNAL |
| `cell_id` | INTEGER | Physical Cell ID from `CellIdentityLte.getCi()` or `CellIdentityNr.getNci()` | Nullable | Integer | **RESTRICTED — never uploaded to backend** |
| `tac` | INTEGER | Tracking Area Code; used only for local session diagnostics | Nullable | Integer | **RESTRICTED — never uploaded to backend** |
| `h3_index_res9` | TEXT | H3 hexagon index at resolution 9 (~174m edge), computed on-device from GPS fix immediately before discarding raw coordinates | NOT NULL | H3 cell ID string, e.g. "891f1d4847fffff" | INTERNAL |
| `location_accuracy_m` | REAL | Horizontal accuracy of the GPS fix used for H3 coarsening, from `Location.getAccuracy()` | Nullable | Metres | INTERNAL |
| `is_registered` | INTEGER | Whether this cell is the registered serving cell (`CellInfo.isRegistered()`) | NOT NULL | Boolean: 0 = false, 1 = true | INTERNAL |
| `is_uploaded` | INTEGER | Whether this record has been successfully uploaded to the backend | NOT NULL | Boolean: 0 = pending, 1 = uploaded, −1 = permanently failed | INTERNAL |

> [!NOTE]
> `cell_id` and `tac` are stored locally to aid session diagnostics and future cell-tower location cross-referencing (e.g., against OpenCelliD). They are **never serialised into the upload payload**. The upload serialiser must explicitly exclude these fields.

> [!CAUTION]
> All signal fields (`rsrp_dbm`, `rsrq_db`, etc.) must be checked for `Integer.MAX_VALUE` from the Android API before storage. Any `Integer.MAX_VALUE` value must be converted to `null` before insertion into Room. Failure to do so will produce wildly incorrect aggregates on the backend.

---

### 2.3 ConnectivityProbe (Device)

**Purpose**: Records the outcome of a staged connectivity probe (DNS → TCP → TLS → HTTP → Transfer) paired with the nearest-in-time radio measurement.

**Room entity name**: `ConnectivityProbe`  
**Table name**: `connectivity_probe`

| Field Name | Data Type | Purpose | Nullable | Units / Format | Privacy Classification |
|---|---|---|---|---|---|
| `probe_id` | TEXT | Primary key; UUID v4 | NOT NULL | UUID v4 string | INTERNAL |
| `session_id` | TEXT | Foreign key → `SurveySession.session_id` | NOT NULL | UUID v4 string | INTERNAL |
| `paired_measurement_id` | TEXT | Foreign key → `RadioMeasurement.measurement_id`; the nearest-in-time radio measurement within 5 seconds | Nullable | UUID v4 string; `null` if no measurement within 5-second window | INTERNAL |
| `timestamp_ms` | INTEGER | Device clock time when probe was initiated | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `target_endpoint` | TEXT | Full URL of the probe endpoint (our controlled server) | NOT NULL | URL string, e.g. "https://probe.coveragetruth.example.com/probe" | INTERNAL |
| `dns_duration_ms` | INTEGER | Time taken for DNS resolution of the probe hostname | Nullable | Milliseconds; `null` if DNS was resolved from cache without measurable delay | INTERNAL |
| `tcp_duration_ms` | INTEGER | Time taken for TCP connection to port 443 | Nullable | Milliseconds; `null` if TCP connect failed or was skipped | INTERNAL |
| `tls_duration_ms` | INTEGER | Time taken for TLS handshake | Nullable | Milliseconds; `null` if TLS failed or was skipped | INTERNAL |
| `http_response_ms` | INTEGER | Time from HTTP request sent to first byte of response received (TTFB) | Nullable | Milliseconds; `null` if HTTP stage failed or was skipped | INTERNAL |
| `transfer_size_bytes` | INTEGER | Number of bytes received in the response body | Nullable | Bytes; `null` if transfer failed | INTERNAL |
| `http_status_code` | INTEGER | HTTP status code returned by the probe endpoint | Nullable | Integer, e.g. 200; `null` if HTTP stage was not reached | INTERNAL |
| `success` | INTEGER | Whether the full probe pipeline completed successfully (all stages passed, HTTP 200) | NOT NULL | Boolean: 0 = failed, 1 = success | INTERNAL |
| `failure_stage` | TEXT | The stage at which the probe pipeline failed | Nullable | Enum: `DNS` / `TCP` / `TLS` / `HTTP` / `TRANSFER` / `NONE`; `null` or `NONE` if success | INTERNAL |
| `error_detail` | TEXT | Machine-readable error message or exception type at the failure stage | Nullable | String, e.g. "java.net.SocketTimeoutException" | INTERNAL |
| `server_health_at_probe` | TEXT | Health status of the probe endpoint at the time of this probe, from `/health` check | Nullable | Enum: `HEALTHY` / `DEGRADED` / `UNREACHABLE`; `null` if health check was not performed | INTERNAL |
| `is_uploaded` | INTEGER | Upload status of this probe record | NOT NULL | Boolean: 0 = pending, 1 = uploaded, −1 = permanently failed | INTERNAL |

---

## 3. Backend SQLite Schema

The backend database stores server-side copies of measurements (stripped of RESTRICTED fields), contributor records, geographic aggregates, and validation audit events.

### 3.1 Contributor

**Purpose**: Tracks pseudonymous contributors. The `contributor_id` is a device-generated UUID v4 and is the only link between the device and its submissions. No PII is stored.

**Table name**: `contributor`

| Field Name | Data Type | Purpose | Nullable | Units / Format | Privacy Classification |
|---|---|---|---|---|---|
| `contributor_id` | TEXT | Primary key; pseudonymous UUID v4 generated on-device; never linked to any device identifier | NOT NULL | UUID v4 string | INTERNAL |
| `first_seen_at` | INTEGER | Server timestamp when this contributor_id was first seen | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `last_seen_at` | INTEGER | Server timestamp of most recent accepted upload from this contributor | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `total_measurements` | INTEGER | Lifetime count of accepted radio measurements from this contributor | NOT NULL | Count | INTERNAL |
| `daily_measurement_count` | INTEGER | Number of measurements accepted today (resets daily) | NOT NULL | Count | INTERNAL |
| `daily_reset_date` | TEXT | The calendar date on which `daily_measurement_count` was last reset | NOT NULL | ISO 8601 date string, e.g. "2026-11-16" | INTERNAL |
| `status` | TEXT | Contributor account status | NOT NULL | Enum: `ACTIVE` / `RATE_LIMITED` / `FLAGGED` | INTERNAL |
| `flag_reason` | TEXT | Human-readable reason if `status = FLAGGED`; set by ValidationService | Nullable | String | INTERNAL |

---

### 3.2 RadioMeasurement (Backend)

**Purpose**: Server-side copy of radio measurements, stripped of RESTRICTED fields (`cell_id`, `tac`). Includes server-assigned metadata and validation status.

**Table name**: `radio_measurement`

| Field Name | Data Type | Purpose | Nullable | Units / Format | Privacy Classification |
|---|---|---|---|---|---|
| `id` | INTEGER | Auto-increment primary key | NOT NULL | Integer | INTERNAL |
| `measurement_id` | TEXT | Client-assigned UUID; used as idempotency key to prevent duplicate ingestion | NOT NULL | UUID v4 string | INTERNAL |
| `session_id` | TEXT | Client session UUID; groups measurements from the same survey session | NOT NULL | UUID v4 string | INTERNAL |
| `contributor_id` | TEXT | Foreign key → `contributor.contributor_id` | NOT NULL | UUID v4 string | INTERNAL |
| `received_at` | INTEGER | Server-side timestamp when this record was received; used to detect clock drift | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `timestamp_ms` | INTEGER | Client-reported timestamp when measurement was taken | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `network_type` | TEXT | Radio access technology | NOT NULL | Enum: `LTE` / `NR` / `WCDMA` / `EDGE` / `UNKNOWN` | INTERNAL |
| `operator_mcc_mnc` | TEXT | Carrier identifier (MCC + MNC); no subscriber information | Nullable | String, e.g. "310260" | INTERNAL |
| `rsrp_dbm` | INTEGER | LTE RSRP | Nullable | dBm, range −140 to −44 | INTERNAL |
| `rsrq_db` | INTEGER | LTE RSRQ | Nullable | dB, range −20 to −3 | INTERNAL |
| `rssnr_db` | INTEGER | LTE RS-SNR (proxy for SINR) | Nullable | dB | INTERNAL |
| `ss_rsrp_dbm` | INTEGER | 5G NR SS-RSRP | Nullable | dBm | INTERNAL |
| `ss_rsrq_db` | INTEGER | 5G NR SS-RSRQ | Nullable | dB | INTERNAL |
| `ss_sinr_db` | INTEGER | 5G NR SS-SINR | Nullable | dB | INTERNAL |
| `h3_index_res9` | TEXT | H3 resolution-9 cell index; coarsened on-device before upload | NOT NULL | H3 cell ID string | INTERNAL |
| `location_accuracy_m` | REAL | GPS fix accuracy used for H3 coarsening | Nullable | Metres | INTERNAL |
| `validation_status` | TEXT | Result of server-side validation | NOT NULL | Enum: `ACCEPTED` / `FLAGGED` / `QUARANTINED` / `EXCLUDED` | INTERNAL |
| `validation_reason` | TEXT | Human-readable reason if not `ACCEPTED` | Nullable | String | INTERNAL |

---

### 3.3 ConnectivityProbe (Backend)

**Purpose**: Server-side copy of connectivity probe records. Includes server-assigned metadata and validation status.

**Table name**: `connectivity_probe`

| Field Name | Data Type | Purpose | Nullable | Units / Format | Privacy Classification |
|---|---|---|---|---|---|
| `id` | INTEGER | Auto-increment primary key | NOT NULL | Integer | INTERNAL |
| `probe_id` | TEXT | Client-assigned UUID; idempotency key | NOT NULL | UUID v4 string | INTERNAL |
| `measurement_id` | TEXT | Foreign key → `radio_measurement.measurement_id`; the paired radio snapshot | Nullable | UUID v4 string; `null` if unpaired | INTERNAL |
| `contributor_id` | TEXT | Foreign key → `contributor.contributor_id` | NOT NULL | UUID v4 string | INTERNAL |
| `received_at` | INTEGER | Server-side receive timestamp | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `timestamp_ms` | INTEGER | Client-reported probe initiation timestamp | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `target_endpoint` | TEXT | URL of the probe endpoint | NOT NULL | URL string | INTERNAL |
| `dns_duration_ms` | INTEGER | DNS resolution duration | Nullable | Milliseconds | INTERNAL |
| `tcp_duration_ms` | INTEGER | TCP connect duration | Nullable | Milliseconds | INTERNAL |
| `tls_duration_ms` | INTEGER | TLS handshake duration | Nullable | Milliseconds | INTERNAL |
| `http_response_ms` | INTEGER | HTTP time-to-first-byte | Nullable | Milliseconds | INTERNAL |
| `transfer_size_bytes` | INTEGER | Response body bytes received | Nullable | Bytes | INTERNAL |
| `http_status_code` | INTEGER | HTTP response code | Nullable | Integer | INTERNAL |
| `success` | INTEGER | Whether probe completed successfully | NOT NULL | Boolean: 0 / 1 | INTERNAL |
| `failure_stage` | TEXT | Stage at which probe failed | Nullable | Enum: `DNS` / `TCP` / `TLS` / `HTTP` / `TRANSFER` / `NONE` | INTERNAL |
| `error_detail` | TEXT | Error message at failure stage | Nullable | String | INTERNAL |
| `server_health_at_probe` | TEXT | Probe server health at time of probe | Nullable | Enum: `HEALTHY` / `DEGRADED` / `UNREACHABLE` | INTERNAL |
| `validation_status` | TEXT | Result of server-side validation | NOT NULL | Enum: `ACCEPTED` / `FLAGGED` / `QUARANTINED` / `EXCLUDED` | INTERNAL |

---

### 3.4 GeographicAggregate

**Purpose**: Pre-computed aggregate statistics per H3 cell × operator × date. The primary data source for the public dashboard. Contains no raw measurements — only computed statistics.

**Table name**: `geographic_aggregate`

| Field Name | Data Type | Purpose | Nullable | Units / Format | Privacy Classification |
|---|---|---|---|---|---|
| `id` | INTEGER | Auto-increment primary key | NOT NULL | Integer | INTERNAL |
| `h3_index` | TEXT | H3 hexagon cell index | NOT NULL | H3 cell ID string | INTERNAL |
| `h3_resolution` | INTEGER | H3 resolution of this aggregate (currently always 9) | NOT NULL | Integer, e.g. 9 | INTERNAL |
| `operator_mcc_mnc` | TEXT | Carrier identifier for this aggregate; `null` for cross-operator aggregate | Nullable | String, e.g. "310260" | INTERNAL |
| `network_type` | TEXT | Radio technology aggregated; `null` for mixed-technology aggregate | Nullable | Enum: `LTE` / `NR` / `WCDMA` / `MIXED` | INTERNAL |
| `time_period` | TEXT | Calendar date of this aggregate | NOT NULL | ISO 8601 date string, e.g. "2026-11-16" | INTERNAL |
| `total_observations` | INTEGER | Total number of `RadioMeasurement` records in this cell × operator × day | NOT NULL | Count | **PUBLIC** |
| `successful_probes` | INTEGER | Number of `ConnectivityProbe` records with `success = 1` in this aggregate | NOT NULL | Count | **PUBLIC** |
| `failed_probes` | INTEGER | Number of `ConnectivityProbe` records with `success = 0` in this aggregate | NOT NULL | Count | **PUBLIC** |
| `success_rate` | REAL | `successful_probes / (successful_probes + failed_probes)`; point estimate | NOT NULL | Fraction 0.0–1.0 | **PUBLIC** |
| `median_latency_ms` | REAL | Median `http_response_ms` across all probes in this aggregate | Nullable | Milliseconds; `null` if no successful probes | **PUBLIC** |
| `p95_latency_ms` | REAL | 95th-percentile `http_response_ms`; key indicator of congestion | Nullable | Milliseconds; `null` if fewer than 20 probes | **PUBLIC** |
| `median_rsrp_dbm` | REAL | Median RSRP across all radio measurements in this aggregate | Nullable | dBm; `null` if no RSRP values available | **PUBLIC** |
| `throughput_kbps_median` | REAL | Median estimated throughput from transfer size and duration | Nullable | kbps; `null` if insufficient data | **PUBLIC** |
| `distinct_contributors` | INTEGER | Number of unique `contributor_id` values in this aggregate | NOT NULL | Count | **PUBLIC** |
| `last_observed_at` | INTEGER | Timestamp of the most recent measurement included in this aggregate | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `phantom_coverage_status` | TEXT | Rule-based phantom-coverage classification | NOT NULL | Enum: `GOOD_COVERAGE` / `DEGRADED_COVERAGE` / `CONGESTED_COVERAGE` / `SUSPECTED_PHANTOM_COVERAGE` / `EXPECTED_POOR_COVERAGE` / `INSUFFICIENT_EVIDENCE` / `ENDPOINT_UNREACHABLE` | **PUBLIC** |
| `phantom_evidence_json` | TEXT | JSON blob explaining the classification: signal values, probe counts, failure stages, rule triggered, human summary | Nullable | JSON string | INTERNAL |
| `beta_alpha` | REAL | Alpha parameter of Beta posterior: `successful_probes + 1` (Jeffreys prior baseline) | NOT NULL | Real number ≥ 1.0 | INTERNAL |
| `beta_beta` | REAL | Beta parameter of Beta posterior: `failed_probes + 1` | NOT NULL | Real number ≥ 1.0 | INTERNAL |
| `ci_lower_95` | REAL | Lower bound of 95% Beta credible interval for probe success rate | NOT NULL | Fraction 0.0–1.0 | **PUBLIC** |
| `ci_upper_95` | REAL | Upper bound of 95% Beta credible interval for probe success rate | NOT NULL | Fraction 0.0–1.0 | **PUBLIC** |
| `meets_publication_threshold` | INTEGER | Whether this aggregate satisfies minimum-sample requirements for public display | NOT NULL | Boolean: 0 = below threshold, 1 = meets threshold | INTERNAL |
| `computed_at` | INTEGER | Server timestamp when this aggregate was last (re)computed | NOT NULL | Milliseconds since Unix epoch | INTERNAL |

> [!NOTE]
> The Beta-Binomial posterior uses a uniform prior (alpha₀ = 1, beta₀ = 1), making `beta_alpha = successful_probes + 1` and `beta_beta = failed_probes + 1`. Credible intervals are computed using the Beta distribution's `ppf(0.025)` and `ppf(0.975)` quantile functions in Python's `scipy.stats.beta`.

---

### 3.5 ValidationEvent

**Purpose**: Immutable audit log of all validation decisions applied to measurements, probes, and sessions. Provides traceability for why records were flagged or excluded.

**Table name**: `validation_event`

| Field Name | Data Type | Purpose | Nullable | Units / Format | Privacy Classification |
|---|---|---|---|---|---|
| `id` | INTEGER | Auto-increment primary key | NOT NULL | Integer | INTERNAL |
| `target_id` | TEXT | UUID of the measurement, probe, or session that was validated | NOT NULL | UUID string matching `measurement_id`, `probe_id`, or `session_id` | INTERNAL |
| `target_type` | TEXT | Type of the validated record | NOT NULL | Enum: `RADIO_MEASUREMENT` / `CONNECTIVITY_PROBE` / `SESSION` | INTERNAL |
| `event_type` | TEXT | Specific validation rule that fired | NOT NULL | Enum: `DUPLICATE` / `TIMESTAMP_REPLAY` / `IMPOSSIBLE_MOVEMENT` / `IMPLAUSIBLE_SIGNAL` / `RATE_LIMIT` / `EXCESSIVE_THROUGHPUT` | INTERNAL |
| `old_status` | TEXT | Validation status of the record before this event | NOT NULL | Enum: `ACCEPTED` / `FLAGGED` / `QUARANTINED` / `EXCLUDED` | INTERNAL |
| `new_status` | TEXT | Validation status of the record after this event | NOT NULL | Enum: `ACCEPTED` / `FLAGGED` / `QUARANTINED` / `EXCLUDED` | INTERNAL |
| `reason` | TEXT | Human-readable explanation of why this rule fired | NOT NULL | String, e.g. "RSRP value −141 dBm is outside valid range −140 to −44 dBm" | INTERNAL |
| `created_at` | INTEGER | Server timestamp when this event was created | NOT NULL | Milliseconds since Unix epoch | INTERNAL |
| `validator_version` | TEXT | Version string of the validation rule set that generated this event | NOT NULL | Semver string, e.g. "1.2.0" | INTERNAL |

---

## 4. Entity Relationship Diagram

This diagram shows all entity relationships across both Android Room (device-side) and backend SQLite schemas.

```mermaid
erDiagram
    %% Android Room Entities
    SurveySession {
        TEXT session_id PK
        INTEGER started_at
        INTEGER ended_at
        TEXT operator_name
        TEXT device_model
        INTEGER android_version
        INTEGER measurement_count
        TEXT upload_status
        TEXT notes
    }

    RadioMeasurementDevice {
        TEXT measurement_id PK
        TEXT session_id FK
        INTEGER timestamp_ms
        TEXT network_type
        INTEGER rsrp_dbm
        INTEGER rsrq_db
        INTEGER rssnr_db
        INTEGER ss_rsrp_dbm
        INTEGER ss_rsrq_db
        INTEGER ss_sinr_db
        INTEGER cell_id
        INTEGER tac
        TEXT h3_index_res9
        REAL location_accuracy_m
        INTEGER is_registered
        INTEGER is_uploaded
    }

    ConnectivityProbeDevice {
        TEXT probe_id PK
        TEXT session_id FK
        TEXT paired_measurement_id FK
        INTEGER timestamp_ms
        TEXT target_endpoint
        INTEGER dns_duration_ms
        INTEGER tcp_duration_ms
        INTEGER tls_duration_ms
        INTEGER http_response_ms
        INTEGER success
        TEXT failure_stage
        TEXT server_health_at_probe
        INTEGER is_uploaded
    }

    %% Backend Entities
    Contributor {
        TEXT contributor_id PK
        INTEGER first_seen_at
        INTEGER last_seen_at
        INTEGER total_measurements
        INTEGER daily_measurement_count
        TEXT status
        TEXT flag_reason
    }

    RadioMeasurementBackend {
        INTEGER id PK
        TEXT measurement_id
        TEXT session_id
        TEXT contributor_id FK
        INTEGER received_at
        INTEGER timestamp_ms
        TEXT network_type
        TEXT operator_mcc_mnc
        INTEGER rsrp_dbm
        INTEGER rsrq_db
        TEXT h3_index_res9
        TEXT validation_status
        TEXT validation_reason
    }

    ConnectivityProbeBackend {
        INTEGER id PK
        TEXT probe_id
        TEXT measurement_id FK
        TEXT contributor_id FK
        INTEGER received_at
        INTEGER timestamp_ms
        INTEGER success
        TEXT failure_stage
        TEXT validation_status
    }

    GeographicAggregate {
        INTEGER id PK
        TEXT h3_index
        INTEGER h3_resolution
        TEXT operator_mcc_mnc
        TEXT time_period
        INTEGER total_observations
        REAL success_rate
        REAL median_rsrp_dbm
        TEXT phantom_coverage_status
        REAL beta_alpha
        REAL beta_beta
        REAL ci_lower_95
        REAL ci_upper_95
        INTEGER meets_publication_threshold
    }

    ValidationEvent {
        INTEGER id PK
        TEXT target_id
        TEXT target_type
        TEXT event_type
        TEXT old_status
        TEXT new_status
        TEXT reason
        TEXT validator_version
    }

    %% Device-side relationships
    SurveySession ||--o{ RadioMeasurementDevice : "contains"
    SurveySession ||--o{ ConnectivityProbeDevice : "contains"
    RadioMeasurementDevice ||--o{ ConnectivityProbeDevice : "paired with"

    %% Backend relationships
    Contributor ||--o{ RadioMeasurementBackend : "submits"
    Contributor ||--o{ ConnectivityProbeBackend : "submits"
    RadioMeasurementBackend ||--o{ ConnectivityProbeBackend : "paired with"
    RadioMeasurementBackend }o--|| GeographicAggregate : "aggregated into"
    ConnectivityProbeBackend }o--|| GeographicAggregate : "aggregated into"
    RadioMeasurementBackend ||--o{ ValidationEvent : "generates"
    ConnectivityProbeBackend ||--o{ ValidationEvent : "generates"
```

---

## 5. Index Recommendations

Proper indexing is critical for query performance, particularly as measurement volume grows. The following indexes are recommended at schema creation time.

### 5.1 Android Room Indexes

```sql
-- Fast lookup of pending uploads
CREATE INDEX idx_radio_measurement_is_uploaded
    ON radio_measurement (is_uploaded, session_id);

CREATE INDEX idx_connectivity_probe_is_uploaded
    ON connectivity_probe (is_uploaded, session_id);

-- Fast session detail queries
CREATE INDEX idx_radio_measurement_session
    ON radio_measurement (session_id, timestamp_ms);

CREATE INDEX idx_connectivity_probe_session
    ON connectivity_probe (session_id, timestamp_ms);

-- Fast probe-pairing lookup (nearest measurement within 5s)
CREATE INDEX idx_radio_measurement_timestamp
    ON radio_measurement (timestamp_ms);
```

### 5.2 Backend SQLite Indexes

```sql
-- Idempotency checks (must be UNIQUE)
CREATE UNIQUE INDEX idx_radio_measurement_id
    ON radio_measurement (measurement_id);

CREATE UNIQUE INDEX idx_connectivity_probe_id
    ON connectivity_probe (probe_id);

-- Contributor queries
CREATE INDEX idx_radio_measurement_contributor
    ON radio_measurement (contributor_id, timestamp_ms);

CREATE INDEX idx_connectivity_probe_contributor
    ON connectivity_probe (contributor_id, timestamp_ms);

-- Aggregation queries (the most frequent backend query)
CREATE INDEX idx_radio_measurement_h3_time
    ON radio_measurement (h3_index_res9, timestamp_ms, validation_status);

CREATE INDEX idx_connectivity_probe_h3_time
    ON connectivity_probe (measurement_id, timestamp_ms, validation_status);

-- Geographic aggregate lookups (dashboard serving)
CREATE UNIQUE INDEX idx_geographic_aggregate_cell_operator_date
    ON geographic_aggregate (h3_index, operator_mcc_mnc, time_period);

CREATE INDEX idx_geographic_aggregate_status
    ON geographic_aggregate (phantom_coverage_status, meets_publication_threshold);

-- Validation event audit queries
CREATE INDEX idx_validation_event_target
    ON validation_event (target_id, target_type, created_at);

CREATE INDEX idx_validation_event_type
    ON validation_event (event_type, created_at);
```

---

## 6. Data Retention Policy

> [!IMPORTANT]
> The data retention policy is a privacy commitment, not just a storage optimisation. Changes to retention periods must be reflected in the user-facing consent screen and privacy policy.

### 6.1 Device-Side Retention (Android Room)

| Record Type | Retention Rule | Rationale |
|---|---|---|
| `SurveySession` | Retained indefinitely on device | Sessions provide user-facing history; small storage footprint |
| `RadioMeasurement` where `is_uploaded = 1` | Purged 7 days after upload date | Uploaded records serve no further purpose; reduces local storage usage |
| `RadioMeasurement` where `is_uploaded = 0` | Retained until successfully uploaded | Must not lose unsynced data |
| `RadioMeasurement` where `is_uploaded = -1` | Retained 30 days, then purged | Allow time for manual diagnosis; then remove |
| `ConnectivityProbe` where `is_uploaded = 1` | Purged 7 days after upload date | Same as radio measurements |
| `ConnectivityProbe` where `is_uploaded = 0 or -1` | Same as radio measurements | Same as above |

The cleanup is performed by a periodic `CleanupWorker` that runs daily when the device is charging and connected to WiFi.

### 6.2 Backend Retention

| Table | Retention Period | Rationale |
|---|---|---|
| `radio_measurement` | **90 days** from `received_at` | Sufficient for research analysis; minimises PII exposure window |
| `connectivity_probe` | **90 days** from `received_at` | Same as radio measurements |
| `contributor` | **Until explicit deletion request** | Required for rate-limiting and fraud detection; can be deleted on user request |
| `geographic_aggregate` | **Permanent** | No PII; forms the public coverage record |
| `validation_event` | **180 days** | Longer retention needed for security audit and rule tuning |

> [!NOTE]
> When a contributor requests deletion, the following steps are taken:
> 1. `contributor` record is deleted.
> 2. All `radio_measurement` and `connectivity_probe` records with that `contributor_id` are deleted.
> 3. All `validation_event` records referencing those measurements are deleted.
> 4. `geographic_aggregate` records are **not** deleted (they are pre-computed statistics with no link to any individual contributor).
> 5. The user is notified that aggregate statistics may still reflect their historical measurements, but these cannot be re-identified.

### 6.3 Tiered Access to Retained Data

| Data Type | Public Dashboard | Research API (internal) | Admin (server-local) |
|---|---|---|---|
| `geographic_aggregate` (threshold-met) | ✅ Full access | ✅ Full access | ✅ Full access |
| `geographic_aggregate` (below threshold) | ❌ Not displayed | ✅ Visible with flag | ✅ Full access |
| `radio_measurement` | ❌ Not exposed | ✅ Within 90-day window | ✅ Full access |
| `connectivity_probe` | ❌ Not exposed | ✅ Within 90-day window | ✅ Full access |
| `contributor` | ❌ Not exposed | ❌ Not exposed | ✅ Full access |
| `validation_event` | ❌ Not exposed | ❌ Not exposed | ✅ Full access |
