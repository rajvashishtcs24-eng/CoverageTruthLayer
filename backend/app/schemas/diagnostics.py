"""Pydantic schemas for network diagnostics."""
from typing import Dict, Optional, Any
from pydantic import BaseModel


class DiagnosticsSummaryResponse(BaseModel):
    total_episodes: int
    successful_episodes: int
    failed_episodes: int
    suspected_phantom_hexagons: int
    active_contributors: int
    last_data_update: int


class HexagonDiagnosticsDetail(BaseModel):
    h3_index: str
    status: str
    operator_mcc_mnc: Optional[str] = None
    network_type: Optional[str] = None
    sample_count: int
    distinct_contributors: int
    success_rate: float
    median_latency_ms: Optional[float] = None
    median_rsrp_dbm: Optional[float] = None
    evidence: Optional[Dict[str, Any]] = None
    failure_breakdown: Dict[str, int]
    meets_publication_threshold: bool
