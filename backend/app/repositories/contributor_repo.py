"""Repository for Contributor entity."""
import time
from datetime import datetime, timezone
from sqlalchemy.orm import Session
from app.models.contributor import Contributor


class ContributorRepository:
    def __init__(self, db: Session):
        self.db = db

    def get_or_create(self, contributor_id: str) -> Contributor:
        now_ms = int(time.time() * 1000)
        today_date = datetime.now(timezone.utc).strftime("%Y-%m-%d")

        contributor = self.db.query(Contributor).filter(Contributor.contributor_id == contributor_id).first()
        if not contributor:
            contributor = Contributor(
                contributor_id=contributor_id,
                first_seen_at=now_ms,
                last_seen_at=now_ms,
                total_measurements=0,
                daily_measurement_count=0,
                daily_reset_date=today_date,
                status="ACTIVE",
            )
            self.db.add(contributor)
            self.db.commit()
            self.db.refresh(contributor)
        else:
            if contributor.daily_reset_date != today_date:
                contributor.daily_measurement_count = 0
                contributor.daily_reset_date = today_date
            contributor.last_seen_at = now_ms
            self.db.commit()

        return contributor

    def increment_counts(self, contributor_id: str, count: int):
        now_ms = int(time.time() * 1000)
        contributor = self.db.query(Contributor).filter(Contributor.contributor_id == contributor_id).first()
        if contributor:
            contributor.total_measurements += count
            contributor.daily_measurement_count += count
            contributor.last_seen_at = now_ms
            self.db.commit()
