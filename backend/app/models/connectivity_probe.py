"""SQLAlchemy model for ConnectivityProbe entity on the backend."""
from sqlalchemy import Column, Integer, String, ForeignKey, Index
from app.database import Base


class ConnectivityProbe(Base):
    __tablename__ = "connectivity_probe"

    id = Column(Integer, primary_key=True, autoincrement=True)
    probe_id = Column(String(36), nullable=False, unique=True, index=True)
    measurement_id = Column(String(36), nullable=True, index=True)
    contributor_id = Column(String(36), ForeignKey("contributor.contributor_id"), nullable=False, index=True)
    received_at = Column(Integer, nullable=False)
    timestamp_ms = Column(Integer, nullable=False)
    target_endpoint = Column(String(255), nullable=False)
    dns_duration_ms = Column(Integer, nullable=True)
    tcp_duration_ms = Column(Integer, nullable=True)
    tls_duration_ms = Column(Integer, nullable=True)
    http_response_ms = Column(Integer, nullable=True)
    transfer_size_bytes = Column(Integer, nullable=True)
    http_status_code = Column(Integer, nullable=True)
    success = Column(Integer, nullable=False)  # 0 = failed, 1 = success
    failure_stage = Column(String(20), nullable=True)  # DNS, TCP, TLS, HTTP, TRANSFER, NONE
    error_detail = Column(String(255), nullable=True)
    server_health_at_probe = Column(String(20), nullable=True)
    validation_status = Column(String(20), nullable=False, default="ACCEPTED")


Index("idx_probe_measurement", ConnectivityProbe.measurement_id)
