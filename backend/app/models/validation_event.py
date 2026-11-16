"""SQLAlchemy model for ValidationEvent audit log."""
from sqlalchemy import Column, Integer, String, Index
from app.database import Base


class ValidationEvent(Base):
    __tablename__ = "validation_event"

    id = Column(Integer, primary_key=True, autoincrement=True)
    entity_type = Column(String(50), nullable=False)  # RADIO_MEASUREMENT or CONNECTIVITY_PROBE
    entity_id = Column(String(36), nullable=False, index=True)
    rule_name = Column(String(100), nullable=False)
    action_taken = Column(String(20), nullable=False)  # FLAGGED, QUARANTINED, EXCLUDED
    reason = Column(String(255), nullable=False)
    timestamp_ms = Column(Integer, nullable=False)


Index("idx_val_entity", ValidationEvent.entity_type, ValidationEvent.entity_id)
