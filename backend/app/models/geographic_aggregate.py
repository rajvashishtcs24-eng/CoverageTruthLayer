"""SQLAlchemy model for GeographicAggregate entity on the backend."""
from sqlalchemy import Column, Integer, String, Float, Index
from app.database import Base


class GeographicAggregate(Base):
    __tablename__ = "geographic_aggregate"

    id = Column(Integer, primary_key=True, autoincrement=True)
    h3_index = Column(String(20), nullable=False, index=True)
    h3_resolution = Column(Integer, nullable=False, default=9)
    operator_mcc_mnc = Column(String(10), nullable=True, index=True)
    network_type = Column(String(20), nullable=True)
    time_period = Column(String(10), nullable=False, index=True)
    total_observations = Column(Integer, nullable=False, default=0)
    successful_probes = Column(Integer, nullable=False, default=0)
    failed_probes = Column(Integer, nullable=False, default=0)
    success_rate = Column(Float, nullable=False, default=0.0)
    median_latency_ms = Column(Float, nullable=True)
    p95_latency_ms = Column(Float, nullable=True)
    median_rsrp_dbm = Column(Float, nullable=True)
    throughput_kbps_median = Column(Float, nullable=True)
    distinct_contributors = Column(Integer, nullable=False, default=0)
    last_observed_at = Column(Integer, nullable=False)
    phantom_coverage_status = Column(String(50), nullable=False, default="INSUFFICIENT_EVIDENCE")
    phantom_evidence_json = Column(String, nullable=True)
    beta_alpha = Column(Float, nullable=False, default=1.0)
    beta_beta = Column(Float, nullable=False, default=1.0)
    ci_lower_95 = Column(Float, nullable=False, default=0.0)
    ci_upper_95 = Column(Float, nullable=False, default=1.0)
    meets_publication_threshold = Column(Integer, nullable=False, default=0)  # 0 = false, 1 = true
    computed_at = Column(Integer, nullable=False)


Index("idx_geo_hex_period", GeographicAggregate.h3_index, GeographicAggregate.time_period)
Index("idx_geo_hex_op", GeographicAggregate.h3_index, GeographicAggregate.operator_mcc_mnc)
