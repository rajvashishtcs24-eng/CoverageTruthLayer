"""SQLAlchemy model for ValidationEvent audit log."""
from sqlalchemy import Column, Integer, String, Index
from app.database import Base


class ValidationEvent(Base):
    __tablename__ = "validation_event"

    id = Column(Integer, primary_key=True, autoincrement=True)
    target_id = Column(String(36), nullable=False, index=True)
    target_type = Column(String(50), nullable=False)  # RADIO_MEASUREMENT, CONNECTIVITY_PROBE, SESSION
    event_type = Column(String(100), nullable=False)  # DUPLICATE, TIMESTAMP_REPLAY, IMPOSSIBLE_MOVEMENT, IMPLAUSIBLE_SIGNAL, RATE_LIMIT
    old_status = Column(String(20), nullable=False, default="ACCEPTED")  # ACCEPTED, FLAGGED, QUARANTINED, EXCLUDED
    new_status = Column(String(20), nullable=False)  # ACCEPTED, FLAGGED, QUARANTINED, EXCLUDED
    reason = Column(String(255), nullable=False)
    created_at = Column(Integer, nullable=False)
    validator_version = Column(String(20), nullable=False, default="1.0.0")


Index("idx_val_target", ValidationEvent.target_type, ValidationEvent.target_id)
