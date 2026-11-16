"""Diagnostics router for administrative and operator analysis."""
import json
from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from sqlalchemy import func
from app.database import get_db
from app.schemas.diagnostics import DiagnosticsSummaryResponse, HexagonDiagnosticsDetail
from app.repositories.aggregate_repo import AggregateRepository
from app.models.geographic_aggregate import GeographicAggregate
from app.models.connectivity_probe import ConnectivityProbe
from app.models.radio_measurement import RadioMeasurement

router = APIRouter(prefix="/diagnostics", tags=["Diagnostics"])


@router.get("/summary", response_model=DiagnosticsSummaryResponse)
def get_diagnostics_summary(db: Session = Depends(get_db)):
    """Overview statistics for diagnostics and research views."""
    repo = AggregateRepository(db)
    stats = repo.get_summary_stats()
    return DiagnosticsSummaryResponse(**stats)


@router.get("/hex/{hex_id}", response_model=HexagonDiagnosticsDetail)
def get_hex_diagnostics(hex_id: str, db: Session = Depends(get_db)):
    """Deep-dive diagnostic data for an individual hexagon."""
    repo = AggregateRepository(db)
    agg = repo.get_by_hex(hex_id)
    if not agg:
        raise HTTPException(status_code=404, detail=f"Hexagon {hex_id} not found")

    evidence = json.loads(agg.phantom_evidence_json) if agg.phantom_evidence_json else {}

    # Get failure stage breakdown
    radio_ids = [
        r.measurement_id
        for r in db.query(RadioMeasurement.measurement_id).filter(
            RadioMeasurement.h3_index_res9 == hex_id
        ).all()
    ]

    breakdown = {"DNS": 0, "TCP": 0, "TLS": 0, "HTTP": 0, "TRANSFER": 0}
    if radio_ids:
        failures = db.query(
            ConnectivityProbe.failure_stage, func.count(ConnectivityProbe.id)
        ).filter(
            ConnectivityProbe.measurement_id.in_(radio_ids),
            ConnectivityProbe.success == 0,
        ).group_by(ConnectivityProbe.failure_stage).all()

        for stage, count in failures:
            if stage in breakdown:
                breakdown[stage] = count

    return HexagonDiagnosticsDetail(
        h3_index=agg.h3_index,
        status=agg.phantom_coverage_status,
        operator_mcc_mnc=agg.operator_mcc_mnc,
        network_type=agg.network_type,
        sample_count=agg.total_observations,
        distinct_contributors=agg.distinct_contributors,
        success_rate=agg.success_rate,
        median_latency_ms=agg.median_latency_ms,
        median_rsrp_dbm=agg.median_rsrp_dbm,
        evidence=evidence,
        failure_breakdown=breakdown,
        meets_publication_threshold=bool(agg.meets_publication_threshold),
    )
