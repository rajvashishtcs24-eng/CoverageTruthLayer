"""SQLAlchemy model for Contributor entity."""
from sqlalchemy import Column, String, Integer
from app.database import Base


class Contributor(Base):
    __tablename__ = "contributor"

    contributor_id = Column(String(36), primary_key=True)
    first_seen_at = Column(Integer, nullable=False)
    last_seen_at = Column(Integer, nullable=False)
    total_measurements = Column(Integer, nullable=False, default=0)
    daily_measurement_count = Column(Integer, nullable=False, default=0)
    daily_reset_date = Column(String(10), nullable=False)
    status = Column(String(20), nullable=False, default="ACTIVE")
    flag_reason = Column(String(255), nullable=True)
