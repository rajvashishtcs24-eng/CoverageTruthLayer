"""Pydantic schemas for map aggregation views."""
from typing import List, Optional, Any
from pydantic import BaseModel, Field


class HexagonFeature(BaseModel):
    h3_index: str
    h3_resolution: int = 9
    operator_mcc_mnc: Optional[str] = None
    network_type: Optional[str] = None
    total_observations: int
    successful_probes: int
    failed_probes: int
    success_rate: float
    ci_lower_95: float
    ci_upper_95: float
    median_latency_ms: Optional[float] = None
    median_rsrp_dbm: Optional[float] = None
    phantom_coverage_status: str
    meets_publication_threshold: bool
    distinct_contributors: int
    last_observed_at: int
    boundary: Optional[List[List[float]]] = None  # GeoJSON polygon coordinates [[lat, lng], ...]


class MapSummaryResponse(BaseModel):
    total_hexagons: int
    hexagons: List[HexagonFeature]
    last_updated: int
