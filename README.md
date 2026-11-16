# Coverage Truth Layer: Measuring the Gap Between Mobile Signal and Usable Connectivity

**Theme**: T3 — Telecom and Connectivity  
**Problem Statement**: T3.1 — The Coverage Truth Layer  
**Project Lead & Developer**: Solo Student Developer & Project Owner  

---

## 1. Project Overview

A smartphone frequently displays strong cellular signal bars even when internet requests repeatedly fail or perform poorly. Signal strength alone does not guarantee usable connectivity.

The **Coverage Truth Layer** is an independent, empirical measurement system that compares:
1. **Cellular Radio Conditions**: LTE RSRP, RSRQ, RSSNR (proxy for SINR), Network Technology, Serving Cell status.
2. **Actual Data-Service Performance**: Staged HTTPS probe latency (DNS resolution, TCP connection, TLS handshake, HTTP TTFB), throughput, and failure stage diagnosis.

Locations where strong cellular signal coexists with repeated connectivity failures are classified and highlighted as **Suspected Phantom Coverage**.

---

## 2. System Architecture

```
                  ┌───────────────────────────────────────────────┐
                  │          Android Mobile Client                │
                  │   - TelephonyManager (RSRP, RSRQ, Level)      │
                  │   - OkHttp Staged EventListener               │
                  │   - Location Coarsening (Uber H3 Res 9)       │
                  │   - Jetpack Room Local Offline Buffer         │
                  └───────────────────────┬───────────────────────┘
                                          │ Batch Upload (JSON/HTTPS)
                                          ▼
                  ┌───────────────────────────────────────────────┐
                  │            FastAPI Backend Engine             │
                  │   - Pydantic Schema Validation                │
                  │   - Idempotent Ingestion & Duplicate Drop     │
                  │   - H3 Res 9 Geographic Aggregation           │
                  │   - Explainable Rule-Based Phantom Detector   │
                  │   - SciPy Beta Posterior & 95% CI             │
                  │   - SQLite Storage (SQLAlchemy ORM)           │
                  └───────────────────────┬───────────────────────┘
                                          │ REST API
                                          ▼
                  ┌───────────────────────────────────────────────┐
                  │          React + TypeScript Dashboard         │
                  │   - Interactive Leaflet Map                   │
                  │   - Uber H3 Polygon Overlays & Legend         │
                  │   - Credible Intervals & Latency Analysis     │
                  │   - Internal Research & Public Threshold View │
                  └───────────────────────────────────────────────┘
```

---

## 3. Directory Layout

- **`android/`**: Production Android client (Kotlin, Jetpack Compose, Room, OkHttp, Location).
- **`backend/`**: FastAPI backend engine (Python 3.14, SQLAlchemy, SQLite, Pydantic, H3, SciPy).
- **`frontend/`**: Web dashboard (React 19, TypeScript, Vite, Leaflet, H3-js).
- **`docs/`**: Approved system architecture, database schema, API contracts, ADRs, and M0 report.
- **`spike/m0-feasibility/`**: M0 empirical feasibility spike verified on physical Huawei EVE-LX9.

---

## 4. Setup & Execution Guide

### A. Backend (FastAPI)

1. Navigate to `backend/` and activate the virtual environment:
   ```bash
   cd backend
   .venv\Scripts\activate   # Windows
   # source .venv/bin/activate  # Linux/macOS
   ```
2. Run automated tests:
   ```bash
   pytest -v
   ```
3. Start the FastAPI development server:
   ```bash
   uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
   ```
   Interactive API documentation will be available at:
   - **Swagger UI**: `http://localhost:8000/docs`
   - **ReDoc**: `http://localhost:8000/redoc`

### B. Frontend (React + Vite)

1. Navigate to `frontend/`:
   ```bash
   cd frontend
   npm install
   ```
2. Build production assets:
   ```bash
   npm run build
   ```
3. Run the development server:
   ```bash
   npm run dev
   ```
   Dashboard will be accessible at `http://localhost:5173`.

### C. Android Application

1. Navigate to `android/`:
   ```bash
   cd android
   ```
2. Run unit tests and assemble the debug APK:
   ```bash
   .\gradlew.bat test assembleDebug
   ```
3. Install the APK onto a connected physical test device or emulator:
   ```bash
   .\gradlew.bat installDebug
   ```

---

## 5. Milestone Progress & Roadmap

- [x] **M0: Technical Feasibility Spike** — Verified on physical Huawei EVE-LX9 (Android 10, Airtel LTE).
- [x] **M1: Project Foundations & Setup** — Established Android, FastAPI, and React project structures with passing tests and verified builds.
- [ ] **M2: Android Radio Measurement Engine**
- [ ] **M3: Connectivity Probe Engine**
- [ ] **M4: Local Storage and Offline Synchronisation**
- [ ] **M5: Backend Ingestion and Storage**
- [ ] **M6: Validation and Geographic Aggregation**
- [ ] **M7: Phantom Coverage Detection**
- [ ] **M8: Statistical Confidence Engine**
- [ ] **M9: Coverage Truth Web Dashboard**
- [ ] **M10: Field Evaluation and Report**
