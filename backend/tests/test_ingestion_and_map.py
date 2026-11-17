"""Test batch ingestion, duplicate handling, rate limits, and map queries."""
import time
import uuid
import pytest
import h3
from app.database import engine
from app.config import settings


def test_sqlite_wal_mode():
    """Verify SQLite WAL mode and synchronous=NORMAL are active."""
    with engine.connect() as conn:
        res = conn.exec_driver_sql("PRAGMA journal_mode;").scalar()
        assert res.upper() == "WAL"
        sync = conn.exec_driver_sql("PRAGMA synchronous;").scalar()
        # 1 = NORMAL
        assert sync == 1


def test_batch_ingest_and_map_flow(client):
    contributor_id = str(uuid.uuid4())
    session_id = str(uuid.uuid4())
    measurement_id = str(uuid.uuid4())
    probe_id = str(uuid.uuid4())
    hex_id = h3.latlng_to_cell(28.6139, 77.2090, 9)

    payload = {
        "batch_id": str(uuid.uuid4()),
        "contributor_id": contributor_id,
        "sent_at": int(time.time() * 1000),
        "measurements": [
            {
                "measurement_id": measurement_id,
                "session_id": session_id,
                "timestamp_ms": int(time.time() * 1000),
                "network_type": "LTE",
                "operator_mcc_mnc": "40445",
                "rsrp_dbm": -88,
                "rsrq_db": -10,
                "rssnr_db": None,
                "h3_index_res9": hex_id,
                "location_accuracy_m": 12.5,
            }
        ],
        "probes": [
            {
                "probe_id": probe_id,
                "measurement_id": measurement_id,
                "timestamp_ms": int(time.time() * 1000),
                "target_endpoint": "https://connectivitycheck.gstatic.com/generate_204",
                "dns_duration_ms": 45,
                "tcp_duration_ms": 60,
                "tls_duration_ms": 75,
                "http_response_ms": 120,
                "transfer_size_bytes": 0,
                "http_status_code": 204,
                "success": True,
                "failure_stage": "NONE",
            }
        ],
    }

    # 1. Post batch -> 202 Accepted
    res = client.post("/api/v1/measurements/batch", json=payload)
    assert res.status_code == 202
    data = res.json()
    assert data["accepted_measurements"] == 1
    assert data["accepted_probes"] == 1
    assert data["rejected_records"] == 0

    # 2. Resend same batch (idempotency check) -> 202 Accepted, 0 new accepted
    res_dup = client.post("/api/v1/measurements/batch", json=payload)
    assert res_dup.status_code == 202
    data_dup = res_dup.json()
    assert data_dup["accepted_measurements"] == 0
    assert data_dup["accepted_probes"] == 0
    assert data_dup["rejected_records"] == 2  # Both skipped

    # 3. Query map summary (research view to see single contributor record)
    map_res = client.get("/api/v1/map/summary?include_insufficient=true")
    assert map_res.status_code == 200
    map_data = map_res.json()
    assert map_data["total_hexagons"] >= 1
    hex_feat = map_data["hexagons"][0]
    assert hex_feat["h3_index"] == hex_id
    assert hex_feat["total_observations"] == 1
    assert hex_feat["successful_probes"] == 1
    assert hex_feat["success_rate"] == 1.0

    # 4. Query diagnostics summary
    diag_res = client.get("/api/v1/diagnostics/summary")
    assert diag_res.status_code == 200
    diag_data = diag_res.json()
    assert diag_data["total_episodes"] >= 1
    assert diag_data["successful_episodes"] >= 1


def test_rate_limiting_enforcement(client):
    contributor_id = str(uuid.uuid4())
    session_id = str(uuid.uuid4())

    # Build an oversized batch exceeding hourly limit (51 measurements > 50)
    measurements = []
    for i in range(51):
        measurements.append({
            "measurement_id": str(uuid.uuid4()),
            "session_id": session_id,
            "timestamp_ms": int(time.time() * 1000) - (i * 100),
            "network_type": "LTE",
            "operator_mcc_mnc": "40445",
            "rsrp_dbm": -92,
            "rsrq_db": -11,
            "rssnr_db": None,
            "h3_index_res9": h3.latlng_to_cell(28.6139, 77.2090, 9),
            "location_accuracy_m": 10.0,
        })

    payload = {
        "batch_id": str(uuid.uuid4()),
        "contributor_id": contributor_id,
        "sent_at": int(time.time() * 1000),
        "measurements": measurements,
        "probes": [],
    }

    # Should be rejected with 429
    res = client.post("/api/v1/measurements/batch", json=payload)
    assert res.status_code == 429
    assert "RATE_LIMIT_EXCEEDED" in res.json()["detail"]
