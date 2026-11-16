"""Pydantic schemas for measurement ingestion."""
from typing import List, Optional
from pydantic import BaseModel, Field


class RadioMeasurementIngest(BaseModel):
    measurement_id: str = Field(..., description="UUID v4 measurement identifier")
    session_id: str = Field(..., description="UUID v4 session identifier")
    timestamp_ms: int = Field(..., description="Timestamp in epoch ms")
    network_type: str = Field(..., description="LTE, NR, WCDMA, etc.")
    operator_mcc_mnc: Optional[str] = Field(None, description="5 or 6 digit MCC-MNC")
    rsrp_dbm: Optional[int] = Field(None, description="LTE RSRP in dBm (-140 to -44)")
    rsrq_db: Optional[int] = Field(None, description="LTE RSRQ in dB (-20 to -3)")
    rssnr_db: Optional[int] = Field(None, description="LTE RS-SNR proxy in 0.1 dB; nullable")
    ss_rsrp_dbm: Optional[int] = Field(None, description="5G NR SS-RSRP in dBm")
    ss_rsrq_db: Optional[int] = Field(None, description="5G NR SS-RSRQ in dB")
    ss_sinr_db: Optional[int] = Field(None, description="5G NR SS-SINR in dB")
    h3_index_res9: str = Field(..., description="H3 Res 9 index computed on-device")
    location_accuracy_m: Optional[float] = Field(None, description="Location horizontal accuracy in meters")


class ConnectivityProbeIngest(BaseModel):
    probe_id: str = Field(..., description="UUID v4 probe identifier")
    measurement_id: Optional[str] = Field(None, description="Paired radio measurement UUID if paired")
    timestamp_ms: int = Field(..., description="Timestamp in epoch ms")
    target_endpoint: str = Field(..., description="Probe target URL")
    dns_duration_ms: Optional[int] = Field(None, description="DNS resolution time in ms")
    tcp_duration_ms: Optional[int] = Field(None, description="TCP connect time in ms")
    tls_duration_ms: Optional[int] = Field(None, description="TLS handshake time in ms")
    http_response_ms: Optional[int] = Field(None, description="HTTP TTFB in ms")
    transfer_size_bytes: Optional[int] = Field(None, description="Bytes transferred")
    http_status_code: Optional[int] = Field(None, description="HTTP response code")
    success: bool = Field(..., description="Whether probe succeeded")
    failure_stage: Optional[str] = Field(None, description="DNS, TCP, TLS, HTTP, TRANSFER, or NONE")
    error_detail: Optional[str] = Field(None, description="Error message if failed")


class BatchIngestRequest(BaseModel):
    batch_id: str = Field(..., description="UUID v4 batch identifier")
    contributor_id: str = Field(..., description="Pseudonymous contributor UUID")
    sent_at: int = Field(..., description="Client send timestamp in epoch ms")
    measurements: List[RadioMeasurementIngest] = Field(default_factory=list)
    probes: List[ConnectivityProbeIngest] = Field(default_factory=list)


class BatchIngestResponse(BaseModel):
    batch_id: str
    accepted_measurements: int
    accepted_probes: int
    rejected_records: int
    server_timestamp: int
    status: str
