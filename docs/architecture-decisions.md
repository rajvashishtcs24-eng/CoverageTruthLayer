# Coverage Truth Layer — Architecture Decision Records

> **Document Status:** Accepted  
> **Version:** 1.1  
> **Date:** 2026-11-16  
> **Maintained By:** Solo Developer & Project Owner

---

## Overview

This document records the significant architectural decisions made for the Coverage Truth Layer project using the Architecture Decision Record (ADR) format. Each ADR captures the context that motivated the decision, the decision itself, its consequences (positive and negative), and the alternatives that were considered and rejected.

ADRs are immutable records. When a decision is superseded, a new ADR is written and the original is marked `Superseded by ADR-NNN`. This ensures the history of reasoning is preserved even as the system evolves.

---

## ADR-001: Native Android (Kotlin) over Cross-Platform Framework

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

The Android client must collect radio signal measurements from the device's cellular radio hardware. This requires direct access to Android's `TelephonyManager`, `CellInfo` hierarchy (`CellInfoLte`, `CellInfoNr`, etc.), `TelephonyCallback` (API 31+), `PhoneStateListener` (legacy), `WorkManager`, `FusedLocationProvider`, and foreground service infrastructure.

The developer initially considered cross-platform frameworks to reduce total code volume, since a web or React Native app could theoretically serve iOS users as well.

### Decision

Use **Kotlin for native Android development**. No cross-platform abstraction layer.

### Consequences

#### Positive
- Full, direct access to `TelephonyManager` and all `CellInfo` subclasses without plugin abstraction layers that may lag behind Android API updates.
- `TelephonyCallback` (API 31+) and `PhoneStateListener` are accessed through their documented Java/Kotlin APIs with no intermediary, ensuring correct null-safety behavior and access to all fields including `CellSignalStrengthNr`.
- `WorkManager`, `FusedLocationProvider`, and foreground services integrate naturally via Jetpack libraries that are first-class Kotlin APIs.
- Full control over threading model, coroutines, and lifecycle management.
- No risk of cross-platform plugin breaking on Android OS updates.

#### Negative / Trade-offs
- iOS is not supported. The Coverage Truth Layer prototype is Android-only. This is an acceptable constraint for a campus research project where the developer has Android devices for testing.
- Larger initial codebase than a cross-platform approach if iOS were eventually added.

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **Flutter** | `flutter_telephony` and similar plugins do not expose all `CellInfo` fields (notably `CellInfoNr` for 5G NR, and fine-grained signal strength breakdown). Plugin APIs are community-maintained, lag behind Android API changes, and cannot access `TelephonyCallback`. Fundamental blocker for the core use case. |
| **React Native** | Same limitation as Flutter: `react-native-cell-info` and similar packages do not expose the full `CellInfo` hierarchy. No React Native package provides access to per-stage probe timing in the detail required (DNS/TCP/TLS split timing). |
| **Progressive Web App (PWA)** | Browser JavaScript has no access to cellular radio APIs (`TelephonyManager` is an Android system API). PWAs cannot run foreground services or perform background radio sampling. Completely unsuitable. |

---

## ADR-002: Jetpack Compose for Android UI

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

The Android app requires a UI for: session start/stop controls, live signal metric display, probe result display, and upload status feedback. The developer chose between Android's two supported UI paradigms: the legacy View system with XML layouts, and the modern Jetpack Compose declarative UI.

### Decision

Use **Jetpack Compose** for all Android UI.

### Consequences

#### Positive
- Declarative UI model maps cleanly to Kotlin `StateFlow` / `ViewModel` state; UI updates automatically when state changes.
- No `findViewById`, no view binding boilerplate; less code overall.
- Modern approach aligned with current Android development best practices and Google's recommended direction.
- Better preview tooling in Android Studio (interactive Compose previews).
- Faster iteration: UI changes require only recomposition, not layout inflation.
- Hilt + ViewModel + Compose integration is straightforward and well-documented.

#### Negative / Trade-offs
- Learning curve for Compose (if coming from legacy XML layouts).
- Some Android platform views (e.g., `MapView` for Leaflet-equivalent native maps) require `AndroidView` interop wrappers in Compose, adding minor complexity.
- Compose tooling (especially for animations and complex layouts) can produce confusing recomposition behavior if not structured carefully.

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **XML layouts with View Binding** | More verbose; requires manual state synchronization between UI and data layer; XML attributes for `ConstraintLayout` are complex; Google has signaled XML layouts are legacy. Acceptable technically, but Compose is preferable for a new project. |
| **XML layouts with Data Binding** | Adds XML expression language on top of View system; mixes UI logic into XML; harder to test; not recommended for new projects. |

---

## ADR-003: FastAPI (Python) for Backend

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

The backend must serve as: a measurement ingestion endpoint, a data aggregation engine, a phantom-coverage classifier, and a public map data API. It needs to integrate with scientific Python libraries (scipy for Beta-Binomial statistics, h3-py for geographic indexing). The developer has existing Python familiarity.

### Decision

Use **FastAPI** as the backend web framework.

### Consequences

#### Positive
- **Auto-generated OpenAPI documentation:** FastAPI generates interactive Swagger UI at `/docs` automatically from Pydantic models. This allows the solo developer to verify and test endpoints immediately in the browser without writing manual API documentation.
- **Pydantic v2 validation:** Request body validation, type coercion, and error messages are handled declaratively in model definitions. Validation rules (field ranges, required fields, enum values) are co-located with the data model.
- **Async support:** `async def` route handlers and async SQLAlchemy (with aiosqlite) allow concurrent request handling without blocking.
- **Python data science ecosystem:** Direct access to `scipy`, `h3`, `numpy`, `pandas` within the same process — no inter-service communication needed for statistical calculations.
- **Developer familiarity:** Python is a primary language for the developer, maximizing productivity.
- **Lightweight:** FastAPI with SQLite requires no external services (no Redis, no message queue, no separate database server).

#### Negative / Trade-offs
- FastAPI is less opinionated than Django; it does not include built-in admin interfaces, ORM, or auth framework — these must be assembled from components.
- Python's Global Interpreter Lock (GIL) limits true CPU parallelism; heavy aggregation computation on a single worker would block other requests. Mitigated at prototype scale (campus data volume, few concurrent requests). Resolved in production by moving aggregation to background tasks or worker processes.
- Less mature ecosystem for production auth than Django (no built-in session management, no Django admin).

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **Django REST Framework (DRF)** | Heavier framework; built-in ORM and admin are overkill for prototype; more configuration required to get running; DRF serializers are more verbose than Pydantic models; generates less clean OpenAPI docs by default. |
| **Node.js / Express** | Weaker integration with Python data science stack (scipy, h3-py); would require calling Python as subprocess or separate service for statistical calculations; developer less comfortable with TypeScript/Node on backend. |
| **Go (Gin / Echo)** | Developer unfamiliar with Go; significantly longer ramp-up time; no equivalent of scipy in Go standard library; compiled language overhead for iteration speed. |
| **Flask** | Lacks auto-generated OpenAPI; requires separate validation library (Marshmallow or similar); no async support without extensions; more boilerplate than FastAPI for the same functionality. |

---

## ADR-004: SQLite for Initial Database

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

The backend needs to store: raw measurements, session metadata, contributor records, validation events, geographic aggregates, and upload batch logs. The database must support write-heavy ingestion, read-heavy map queries, and periodic aggregation batch jobs.

Options considered were SQLite (file-based, zero-infrastructure) and PostgreSQL with PostGIS (server-based, full spatial support).

### Decision

Use **SQLite with WAL (Write-Ahead Logging) mode** for the prototype database.

### Consequences

#### Positive
- Zero infrastructure overhead: database is a single `.db` file; no database server to install, configure, or secure.
- File-based: easy to inspect with any SQLite browser (`DB Browser for SQLite`), easy to version snapshots, easy to inspect locally and back up.
- Sufficient performance for campus-scale data: estimated volume of 10,000–100,000 measurements across a semester is well within SQLite's performance envelope for reads and writes.
- WAL mode enables concurrent readers with a single writer; probe ingestion and map reads can proceed simultaneously.
- SQLAlchemy ORM abstracts the database: migrating to PostgreSQL later requires changing the connection string and reviewing any SQLite-specific SQL, with minimal code changes.
- Easy to run in CI (no database server setup required).

#### Negative / Trade-offs
- **Limited write concurrency:** SQLite's WAL mode supports one writer at a time. If multiple Android clients upload batches simultaneously, writes serialize. At prototype scale (≤5 concurrent contributors), this is acceptable; at production scale, it becomes a bottleneck.
- **No native spatial functions:** PostgreSQL+PostGIS provides `ST_DWithin`, `ST_Buffer`, H3 extensions, and spatial indexes. SQLite requires H3 proximity lookups to be computed in Python (via h3-py k-ring traversal) rather than pushed into the database layer. Acceptable at prototype scale.
- **Single-node:** SQLite cannot be distributed. No replication, no read replicas. Acceptable for a single-server campus deployment.
- **No `RETURNING` clause (pre-3.35):** Some insert-then-fetch patterns require two queries. Mitigated by using SQLAlchemy patterns that handle this.

**Migration Trigger:** Migrate to **PostgreSQL + PostGIS** when any of the following occur:
- Concurrent writers begin causing measurable upload latency or write contention (observable as database lock errors or timeouts)
- Spatial proximity queries (e.g. "find all aggregates within 2km of a point") become a bottleneck and require spatial indexes or PostGIS functions like `ST_DWithin`
- Native spatial operations (such as `ST_Buffer` or spatial joins) are needed for advanced geospatial analysis
- Multi-node backend deployment or concurrent external tool access is required

There is no fixed arbitrary row-count trigger (such as 500,000 records) — migration will occur when SQLite's architectural constraints become measurable bottlenecks.

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **PostgreSQL + PostGIS** | Requires running a database server; significantly more complex local development setup; PostGIS extension requires additional installation; overkill for prototype volume; can be migrated later when needed (see migration trigger above). |
| **MongoDB** | Document-store model is a poor fit for the relational aggregation queries central to this system (group by H3+operator+technology+period, join measurements to aggregates). Schema flexibility is not needed; the measurement schema is well-defined. |
| **DuckDB** | Excellent for analytical queries but limited write concurrency and less mature production tooling than SQLite for OLTP workloads like measurement ingestion. Worth reconsidering if analytical query performance becomes a bottleneck. |

---

## ADR-005: H3 for Geographic Indexing

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

Measurements need to be binned into geographic cells for aggregation, visualization, and privacy-preserving location coarsening. Options include H3 (Uber's hexagonal hierarchical spatial index), S2 (Google's spherical geometry library), Geohash (rectangular grid), or a simple lat/lon grid.

### Decision

Use **H3 at resolution 9** as the geographic indexing system across all three layers (Android, backend, frontend).

### Consequences

#### Positive
- **Equal area cells:** H3 resolution-9 hexagons have approximately uniform area (~0.1 km²) and edge length (~174 m). This means observations from different hexagons are statistically comparable — unlike geohash cells which vary in size with latitude.
- **Equidistant neighbors:** Hexagons have exactly 6 neighbors, all at the same center-to-center distance. This simplifies any future spatial smoothing or k-ring neighbor queries.
- **Multi-resolution hierarchy:** H3 supports 16 resolutions. If finer or coarser granularity is needed, resolution can be changed consistently across the system.
- **Library availability:** H3 has first-class libraries for all three layers: `h3-java` (Android/Kotlin), `h3-py` (Python backend), `h3-js` (React frontend). All produce identical `h3_index` strings for the same coordinates.
- **Hexagonal tessellation on a map:** Hexagons render well as a coverage overlay — no visual gaps or ambiguous corners.
- **Resolution 9 specifically:** At ~0.1 km² per cell and ~174 m edge length, resolution 9 provides appropriate campus-scale granularity — coarse enough that a single hexagon contains multiple measurements from different device positions, fine enough to identify specific problem areas within a building cluster.

#### Negative / Trade-offs
- Less familiar than geohash; requires initial learning curve for H3 spatial indexing concepts.
- Requires the H3 library to be pinned consistently across three separate language ecosystems and kept in sync during upgrades.
- Edge effects: measurements near a hexagon boundary may land in adjacent cells, reducing the apparent density of any single area.

**Resolution Choice Rationale:**
| Resolution | Avg. Area | Avg. Edge Length | Use Case |
|-----------|-----------|-----------------|----------|
| 8 | ~0.74 km² | ~461 m | City-block scale; better for privacy at the cost of granularity |
| **9** | **~0.1 km²** | **~174 m** | **Campus scale — chosen** |
| 10 | ~0.015 km² | ~65 m | Building-level; too precise for privacy |

> [!NOTE]
> Resolution 8 (~0.74 km²) is an alternative if privacy analysis determines that resolution 9 is too precise for the data being collected. H3 resolution is configurable across the system: Resolution 9 (~174m edge, ~0.1 km² area) is the default starting point for campus prototyping, and Resolution 8 is available via backend configuration and client settings without code changes.

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **Geohash** | Rectangular cells with highly variable area (cells near the poles are much smaller than cells near the equator); edge discontinuities (adjacent cells may share only a corner, not an edge); the string prefix hierarchy doesn't align neatly with equal-area requirements. |
| **S2 (Google)** | Hierarchically sound and mathematically elegant, but significantly weaker library support for JavaScript (no official h3-js equivalent); less adoption in the geospatial open-source community for this use case; H3 is a better fit given the need for consistent cross-platform client libraries. |
| **Regular lat/lon grid** | Simple to implement, but cells have varying physical size (longitude degrees vary in km with latitude); no hierarchy; poor edge behavior (cells share corners, not edges, at some resolutions). |
| **OpenStreetMap tiles / tile coordinates** | Web Mercator tile coordinates (Z/X/Y) are designed for rendering, not equal-area analysis; tiles at a given zoom level vary significantly in physical size by latitude; not appropriate as an aggregation key. |

---

## ADR-006: Rule-Based Phantom-Coverage Detection (No ML)

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

The core research question is: "Does an area have cellular signal (as measured by RSRP/RSRQ) but fail to provide actual data connectivity?" Detecting this pattern requires a classifier. Options include explicit rule-based classification, unsupervised anomaly detection (Isolation Forest, DBSCAN), or a supervised ML classifier.

### Decision

Use **explicit rule-based classification with configurable thresholds**, implemented as a deterministic `PhantomCoverageDetector`. No machine learning.

### Consequences

#### Positive
- **Explainability:** Every classification result is accompanied by `phantom_evidence_json` documenting exactly which rules fired and with what input values. A researcher can verify any individual classification without understanding a model.
- **No training data required:** The project begins with zero historical measurements. Supervised classifiers require labeled training data that does not yet exist. Rule-based classification works from day one.
- **Deterministic:** Given the same aggregate, the classifier always produces the same result. This simplifies debugging and regression testing.
- **Configurable:** Thresholds (RSRP cutoffs, success rate cutoffs, minimum observations) are defined in `config.toml` and can be adjusted without retraining or redeployment. This allows tuning the system based on field observations.
- **Fast:** Rule evaluation is O(1) per aggregate; no model inference overhead.

#### Negative / Trade-offs
- **Hand-tuned thresholds:** The accuracy of classification depends on threshold values that are set by expert judgment (informed by LTE/5G specs and literature). Incorrect thresholds produce false positives or false negatives.
- **May miss subtle patterns:** A rule-based system cannot learn patterns that aren't explicitly anticipated (e.g., intermittent coverage correlated with time-of-day load patterns). These require temporal ML models.
- **Requires domain expertise:** Setting RSRP thresholds requires understanding of LTE/NR signal strength standards and what constitutes "good" vs. "marginal" signal for data connectivity.

**When to Revisit:** After collecting ≥10,000 labeled observations (confirmed phantom vs. confirmed good), consider:
- **Isolation Forest:** Unsupervised anomaly detection on the (RSRP, success_rate, failure_stage_distribution) feature vector. Good for detecting unusual patterns without labels.
- **Logistic regression with signal features:** With labeled data, train a simple classifier using RSRP, RSRQ, SINR, and success rate as features.
- **Gaussian Process:** For spatial interpolation of success rate surfaces across a campus area.

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **Isolation Forest** | Unsupervised, but requires training data to fit the forest; outputs are anomaly scores (not labeled classifications); results are opaque (cannot explain why a hexagon is classified as anomalous); cannot operate on day-one with zero data. |
| **DBSCAN clustering** | Clusters spatially or feature-wise, but does not directly classify into "phantom" vs. "good" — requires a secondary step to label clusters. No natural mapping to the coverage states defined in this project. |
| **Supervised classifier (SVM, Random Forest)** | Requires ground-truth labeled training data that the project does not have. Cannot bootstrap. Even if collected after a semester, the sample size would be too small for robust supervised learning. |
| **Neural network / deep learning** | Entirely impractical at this scale and data volume. Interpretability is poor. No justification for the complexity. |

---

## ADR-007: Foreground Survey Sessions (Not Always-On Background Tracking)

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

The Android app needs to collect radio and connectivity measurements from contributors. The collection could be: always-on background tracking (measuring whenever the user has the app installed), user-initiated foreground sessions (measuring only when the user explicitly starts a survey), or periodic scheduled background jobs.

### Decision

Use **user-initiated foreground survey sessions**: the user explicitly starts and stops a measurement session. During an active session, a foreground service with a persistent notification collects measurements. No always-on background tracking.

### Consequences

#### Positive
- **User awareness:** Users are always informed when measurement collection is active (foreground notification is mandatory and visible).
- **Battery & probe management:** Default probe interval is 60 seconds; 30-second interval is available for controlled short-duration experiments. Configurable daily probe budgets and battery safeguards prevent unexpected device drain.
- **Android compliance:** Android 8.0+ Doze mode and background execution limits make always-on background services unreliable or impossible without significant workarounds. Foreground services are explicitly exempt from Doze.
- **Android 14 background location restrictions:** Android 14 restricts apps from accessing location in the background without prominent disclosure and user consent. Foreground service with explicit user start avoids this entirely.
- **Battery friendliness:** Measurements are collected only during active sessions, which users control. Users can limit sessions to relevant survey times.
- **Privacy:** Users know exactly when the app is active. No passive data collection.
- **WorkManager misuse avoided:** WorkManager is designed for deferred, deferrable background work (e.g., uploading a batch when charging). It is explicitly not designed for real-time, continuous sensor sampling. Using WorkManager for radio measurement would produce unreliable sampling intervals.

#### Negative / Trade-offs
- **Limited data density:** Data is only collected when contributors actively run the app. Opportunistic measurements from normal device use are not captured. This reduces the volume of data compared to always-on collection.
- **Requires contributor action:** Contributors must remember to start and stop sessions. Passive systems (like commercial wardrivers) collect data automatically.

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **Always-on background service** | Banned by Android 8+ Doze mode; battery-hostile; Google Play Store policies explicitly prohibit apps that persistently run background services without clear user value; likely to be killed by Android's process management; requires complex wake-lock management. |
| **JobScheduler periodic** | Minimum interval is 15 minutes (Android enforces this floor); too infrequent for real-time radio signal snapshots; no guaranteed execution time; not suitable for precise measurement timing. |
| **WorkManager periodic** | Same floor as JobScheduler (15-minute minimum); designed for deferred, deferrable work, not real-time sampling; constraints (charging, Wi-Fi) may prevent execution during relevant field conditions. Used here only for batch upload, which is its intended purpose. |
| **Accessibility service (abuse)** | Could theoretically maintain background execution via accessibility API; but this is an explicitly prohibited misuse of the API and violates Play Store policies. |

---

## ADR-008: Beta-Binomial Bayesian Estimation for Success Rate Uncertainty

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

For each H3 hexagon, the system observes a series of connectivity probes that either succeed or fail (binary outcome). The core output metric is a success rate estimate. With few observations (e.g., 5–20 measurements), a frequentist point estimate (successes / total) is unstable and may be misleadingly confident.

A statistical model is needed that:
1. Provides an uncertainty estimate (interval) alongside the point estimate.
2. Handles small samples correctly (does not give artificially narrow confidence intervals with 3 observations).
3. Is computationally simple (per-hexagon computation must run in milliseconds).

### Decision

Use the **Beta-Binomial model** with a **Beta(1, 1) uniform prior** (non-informative). Report the **posterior mean** as the success rate and the **95% Bayesian credible interval** computed via `scipy.stats.beta.interval(0.95, alpha, beta)`.

**Posterior update rule:**  
Given `s` successes and `f` failures (episode counts):
$$\alpha_{\text{post}} = 1 + s, \quad \beta_{\text{post}} = 1 + f$$
$$\text{Success rate} = \frac{\alpha_{\text{post}}}{\alpha_{\text{post}} + \beta_{\text{post}}}$$

### Consequences

#### Positive
- **Naturally handles binary outcomes:** The Beta distribution is the conjugate prior for the Binomial likelihood, making the posterior update closed-form with no numerical approximation.
- **Small-sample honesty:** The Beta(1,1) prior prevents confident claims from tiny samples. With 0 observations, the CI is [0.025, 0.975] (nearly the full range). Confidence narrows as observations accumulate.
- **Interpretable:** "95% credible interval" has a direct probabilistic interpretation: given the data, there is a 95% probability that the true success rate lies within this interval.
- **Computationally trivial:** Posterior parameters are updated by simple addition; `scipy.stats.beta.interval` is a single library call. No MCMC, no sampling.
- **Honest about uncertainty:** The dashboard can display CI bounds, allowing users to distinguish "12% success rate based on 5 observations" (wide CI) from "12% success rate based on 500 observations" (narrow CI).

#### Negative / Trade-offs
- **Independence assumption violated:** The Beta-Binomial model assumes probe outcomes are independent. In practice, two probes 10 seconds apart from the same device in the same location are correlated — both are affected by the same local network conditions. Using individual probe counts as `n` would lead to underestimated uncertainty (overconfident intervals).
- **Mitigation — Episode aggregation:** This assumption violation is addressed by **episode aggregation**: all probes within a 30-second window from a single contributor are collapsed to one episode. The episode outcome is: success (1 if any probe succeeded), failure (1 if all probes failed). We use episode counts, not individual probe counts, as `n` in the Beta model. This substantially reduces (though does not eliminate) the autocorrelation between observations.

**Episode Aggregation Strategy:**
> A measurement episode is defined as a bounded observation window containing an associated radio reading and a connectivity-probe cycle. All retries within a single probe cycle are collapsed into a single binary outcome (success = at least one probe succeeded; failure = all probes failed). Episode counts — not individual probe counts — are used as n in the Beta-Binomial model to avoid treating correlated retries as independent statistical evidence.  
> Episode success = 1 if at least one probe in the episode succeeded.  
> Episode failure = 1 if all probes in the episode failed.  
> Episodes (not individual probes) are the unit of observation in the Beta-Binomial model.

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **Wilson confidence interval (frequentist)** | Good alternative; Wilson interval is accurate for binary proportions and handles small samples and extreme rates better than normal approximation. However, Bayesian CI integrates more naturally with the prior-based "insufficient evidence" framework and is easier to extend. Wilson CI considered as a supplementary display metric on the dashboard. |
| **Normal approximation (Wald interval)** | `p ± z * sqrt(p(1-p)/n)` is known to be inaccurate for small n and extreme rates (p near 0 or 1) — exactly the cases relevant to phantom coverage (very low success rates). Rejected. |
| **Bootstrapping** | Computationally expensive for per-hexagon aggregation across potentially thousands of hexagons. No analytical closed form; requires resampling. Overkill given the simplicity of the binary outcome model. |
| **Jeffreys prior (Beta(0.5, 0.5))** | Slightly better theoretical properties than Beta(1,1) for extreme rates, but the difference is negligible at the sample sizes encountered in this project (5–200 observations per hexagon). Beta(1,1) is simpler to explain and implement. |

---

## ADR-009: Location Coarsening on Device Before Upload

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

Connectivity measurements are inherently location-stamped. Without location data, hexagon-level aggregation is impossible. With precise GPS coordinates, the uploaded data creates a detailed location trace of each contributor — a significant privacy risk if the backend is compromised.

The question is: at what point in the pipeline should location data be coarsened from raw GPS to hexagon-level granularity?

### Decision

**Compute the H3 cell index (resolution 9) on the Android device** before uploading. Upload only the `h3_index` string and the GPS accuracy estimate in meters. Raw latitude/longitude coordinates never leave the device.

### Consequences

#### Positive
- **Raw GPS coordinates never transmitted or stored server-side.** A breach of the backend database exposes only H3 cell IDs (each covering ~0.1 km²), not precise movement traces.
- **Minimum-necessary-data principle:** The backend receives only the data granularity it actually needs for hexagon-level aggregation. No "we'll delete it later" reliance required.
- **Consistent with informed consent:** Contributors can be clearly told: "Your precise location is never uploaded. The app converts your location to a ~174m hexagon identifier on your device."
- **H3 computation is trivial on Android:** `h3-java.geoToH3(lat, lon, resolution)` is a pure mathematical operation with no I/O; it runs synchronously in microseconds.

#### Negative / Trade-offs
- **Sub-hexagon analysis is impossible:** If future research requires knowing whether measurements came from the north or south half of a hexagon (e.g., per-building granularity), the raw GPS data would be needed. This cannot be recovered from `h3_index` alone.
- **Edge effects:** A contributor walking along a hexagon boundary will have consecutive measurements landing in alternating cells. This creates apparent discontinuities in signal measurements across the boundary. Acceptable at research scale; can be smoothed with H3 k-ring neighbor averaging.
- **Location accuracy is not coarsened:** The `location_accuracy_meters` field is uploaded. This reveals GPS fix quality (e.g., indoors vs. outdoors) but not location. Considered acceptable.

**Future Trade-off:** If the project evolves to require finer spatial resolution (per-building mapping, floor-level disambiguation), raw GPS would be needed. At that point:
- Stronger access controls and encryption at rest are required.
- Explicit, granular consent must be obtained from contributors.
- Backend must be redesigned with field-level encryption for location data.
- Consider differential privacy noise injection before storage.

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **Upload raw GPS → coarsen server-side** | Server stores raw GPS in transit and in the database, even temporarily. Any breach exposes precise location traces. Violates minimum-necessary-data. No benefit over device-side coarsening since the computation is identical. Rejected. |
| **Use geohash instead of H3** | Geohash is a reasonable alternative. Rejected because H3 was already chosen as the geographic indexing system (ADR-005); using H3 on-device maintains consistency with the aggregation layer. |
| **Differential privacy noise injection before H3 mapping** | Add calibrated random noise to GPS coordinates before computing H3 index. This reduces the risk of inference attacks at hexagon boundaries. Adds complexity; at resolution 9 (~174m cells), the coarsening itself provides substantial privacy. Deferred to future consideration. |
| **Never store location (pure radio measurements only)** | Cannot aggregate by geography; defeats the entire purpose of the system. Rejected. |

---

## ADR-010: REST API (Not WebSocket or gRPC) for Prototype

**Status:** Accepted  
**Date:** 2026-11-16  
**Deciders:** Solo Developer & Project Owner

### Context

The Android client needs to submit measurement batches to the backend, and the React dashboard needs to fetch map data. The choice of communication protocol between these components affects developer complexity, debuggability, and future extensibility.

### Decision

Use **REST over HTTPS with JSON** as the communication protocol for all client-server communication in the prototype.

### Consequences

#### Positive
- **Developer familiarity:** Strong familiarity with REST and JSON. Eliminates protocol tooling and cross-compilation overhead for an individual project.
- **Debuggability:** REST+JSON requests are trivially inspectable with curl, Postman, or browser DevTools. This significantly speeds up integration debugging during solo development.
- **OpenAPI documentation:** FastAPI generates full OpenAPI 3.0 docs from REST routes and Pydantic models automatically. This allows immediate testing via Swagger UI (`/docs`) without maintaining manual API docs.
- **Android OkHttp:** OkHttp is a mature, well-tested HTTP client. Retrofit provides type-safe wrapper generation from interface definitions. No additional client library needed.
- **Stateless:** REST's stateless design means no session state must be maintained on the server, simplifying horizontal scaling (not needed for prototype, but good architecture).
- **Batch upload design:** The measurement batch endpoint (`POST /measurements/batch`) efficiently transmits many measurements in a single HTTP request, avoiding the overhead of per-measurement websocket message routing.

#### Negative / Trade-offs
- **No real-time server push:** The React dashboard cannot receive live hexagon updates as new measurements are ingested. Polling at a fixed interval (e.g., every 30 seconds) is required for near-real-time display.
- **JSON payload overhead:** JSON is text-based and verbose compared to binary encoding (Protocol Buffers, MessagePack). For large batches (100 measurements), JSON payload may be 30–50 KB, which is acceptable on mobile data but could be optimized.
- **No streaming:** A batch of 100 measurements is submitted as one atomic request/response. If the connection drops mid-request, the entire batch must be retried. WorkManager handles this with retry logic.

**When to Revisit:**
- If the dashboard requires real-time streaming updates (sub-second hexagon state changes): add a **WebSocket endpoint** (`GET /api/v1/ws/map`) for live dashboard subscriptions. Can be added without changing existing REST endpoints.
- If mobile data consumption becomes a measured concern (exceeds target in M10): consider **Protocol Buffers** for binary encoding of batch upload requests. Android supports proto via `protobuf-java`; FastAPI supports proto via `betterproto`.
- If backend-to-backend communication is added (e.g., separate analytics service): **gRPC** is appropriate for service-to-service calls where the developer controls both ends.

### Alternatives Considered

| Alternative | Why Rejected |
|-------------|-------------|
| **gRPC** | Unnecessary schema definition and gRPC toolchain overhead; requires `.proto` files maintained across Android, Python, and potentially React (gRPC-Web with extra proxy); HTTP/2 support varies on mobile networks; OpenAPI documentation not generated automatically. Appropriate for production microservices but over-engineered for an individual prototype. |
| **GraphQL** | Flexible queries are unnecessary for well-defined, structured measurement data; GraphQL schema design and resolver implementation adds complexity; no meaningful benefit over REST for the access patterns in this project (batch write, filtered reads, single-hex detail). |
| **WebSocket (primary protocol)** | Stateful connections complicate server design; not naturally suited for batch upload patterns; WorkManager's retry logic does not integrate cleanly with persistent WebSocket connections; overkill for the upload pattern. Appropriate as a future extension for dashboard streaming (see Future API Extensions in ADR). |
| **MQTT** | Designed for IoT device-to-broker messaging; no native support in Android without additional library; server must run an MQTT broker as an additional infrastructure component; binary protocol limits debuggability; not appropriate for a research prototype. |

---

*End of Architecture Decision Records v1.0*

---

> [!NOTE]
> When a future architectural decision supersedes one of these ADRs, create a new ADR (ADR-011+), mark the superseded ADR's status as `Superseded by ADR-NNN`, and add a forward reference link. Do not edit the original ADR text — the historical reasoning must be preserved.
