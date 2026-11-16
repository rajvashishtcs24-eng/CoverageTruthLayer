"""SQLAlchemy model for RadioMeasurement entity on the backend."""
from sqlalchemy import Column, Integer, String, Float, ForeignKey, Index
from app.database import Base


class RadioMeasurement(Base):
    __tablename__ = "radio_measurement"

    id = Column(Integer, primary_key=True, autoincrement=True)
    measurement_id = Column(String(36), nullable=False, unique=True, index=True)
    session_id = Column(String(36), nullable=False, index=True)
    contributor_id = Column(String(36), ForeignKey("contributor.contributor_id"), nullable=False, index=True)
    received_at = Column(Integer, nullable=False)
    timestamp_ms = Column(Integer, nullable=False, index=True)
    network_type = Column(String(20), nullable=False)
    operator_mcc_mnc = Column(String(10), nullable=True, index=True)
    rsrp_dbm = Column(Integer, nullable=True)
    rsrq_db = Column(Integer, nullable=True)
    rssnr_db = Column(Integer, nullable=True)
    ss_rsrp_dbm = Column(Integer, nullable=True)
    ss_rsrq_db = Column(Integer, nullable=True)
    ss_sinr_db = Column(Integer, nullable=True)
    h3_index_res9 = Column(String(20), nullable=False, index=True)
    location_accuracy_m = Column(Float, nullable=True)
    validation_status = Column(String(20), nullable=False, default="ACCEPTED")
    validation_reason = Column(String(255), nullable=True)


Index("idx_radio_hex_op", RadioMeasurement.h3_index_res9, RadioMeasurement.operator_mcc_mnc)
Index("idx_radio_session", RadioMeasurement.session_id)
