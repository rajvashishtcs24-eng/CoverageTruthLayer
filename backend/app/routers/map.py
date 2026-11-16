"""Map aggregation router."""
import time
from typing import Optional
from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session
from app.database import get_db
from app.schemas.map import MapSummaryResponse, HexagonFeature
from app.repositories.aggregate_repo import AggregateRepository
from app.services.aggregation_service import AggregationService

router = APIRouter(prefix="/map", tags=["Map"])


@router.get("/summary", response_model=MapSummaryResponse)
def get_map_summary(
    include_insufficient: bool = Query(
        False,
        description="Include cells below publication threshold (internal research view)",
    ),
    db: Session = Depends(get_db),
):
    """Returns aggregated hexagons for map rendering."""
    repo = AggregateRepository(db)
    aggregates = repo.get_all_aggregates(public_only=not include_insufficient)

    features = []
    for agg in aggregates:
        boundary = AggregationService.get_h3_boundary(agg.h3_index)
        features.append(
            HexagonFeature(
                h3_index=agg.h3_index,
                h3_resolution=agg.h3_resolution,
                operator_mcc_mnc=agg.operator_mcc_mnc,
                network_type=agg.network_type,
                total_observations=agg.total_observations,
                successful_probes=agg.successful_probes,
                failed_probes=agg.failed_probes,
                success_rate=agg.success_rate,
                ci_lower_95=agg.ci_lower_95,
                ci_upper_95=agg.ci_upper_95,
                median_latency_ms=agg.median_latency_ms,
                median_rsrp_dbm=agg.median_rsrp_dbm,
                phantom_coverage_status=agg.phantom_coverage_status,
                meets_publication_threshold=bool(agg.meets_publication_threshold),
                distinct_contributors=agg.distinct_contributors,
                last_observed_at=agg.last_observed_at,
                boundary=boundary,
            )
        )

    return MapSummaryResponse(
        total_hexagons=len(features),
        hexagons=features,
        last_updated=int(time.time() * 1000),
    )


@router.get("/hex/{hex_id}", response_model=HexagonFeature)
def get_hexagon_detail(hex_id: str, db: Session = Depends(get_db)):
    """Returns detailed statistics and boundary for a single H3 hexagon."""
    repo = AggregateRepository(db)
    agg = repo.get_by_hex(hex_id)
    if not agg:
        raise HTTPException(status_code=404, detail=f"Hexagon {hex_id} not found")

    boundary = AggregationService.get_h3_boundary(agg.h3_index)
    return HexagonFeature(
        h3_index=agg.h3_index,
        h3_resolution=agg.h3_resolution,
        operator_mcc_mnc=agg.operator_mcc_mnc,
        network_type=agg.network_type,
        total_observations=agg.total_observations,
        successful_probes=agg.successful_probes,
        failed_probes=agg.failed_probes,
        success_rate=agg.success_rate,
        ci_lower_95=agg.ci_lower_95,
        ci_upper_95=agg.ci_upper_95,
        median_latency_ms=agg.median_latency_ms,
        median_rsrp_dbm=agg.median_rsrp_dbm,
        phantom_coverage_status=agg.phantom_coverage_status,
        meets_publication_threshold=bool(agg.meets_publication_threshold),
        distinct_contributors=agg.distinct_contributors,
        last_observed_at=agg.last_observed_at,
        boundary=boundary,
    )
