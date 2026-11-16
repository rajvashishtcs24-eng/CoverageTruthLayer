"""Repository for GeographicAggregate entity."""
from typing import List, Optional
from sqlalchemy.orm import Session
from sqlalchemy import func
from app.models.geographic_aggregate import GeographicAggregate
from app.models.radio_measurement import RadioMeasurement
from app.models.connectivity_probe import ConnectivityProbe
from app.models.contributor import Contributor


class AggregateRepository:
    def __init__(self, db: Session):
        self.db = db

    def get_all_aggregates(self, public_only: bool = True) -> List[GeographicAggregate]:
        query = self.db.query(GeographicAggregate)
        if public_only:
            query = query.filter(GeographicAggregate.meets_publication_threshold == 1)
        return query.all()

    def get_by_hex(self, h3_index: str) -> Optional[GeographicAggregate]:
        return self.db.query(GeographicAggregate).filter(
            GeographicAggregate.h3_index == h3_index
        ).first()

    def get_summary_stats(self):
        total_episodes = self.db.query(func.count(RadioMeasurement.id)).scalar() or 0
        total_probes = self.db.query(func.count(ConnectivityProbe.id)).scalar() or 0
        successful_probes = self.db.query(func.count(ConnectivityProbe.id)).filter(
            ConnectivityProbe.success == 1
        ).scalar() or 0
        failed_probes = total_probes - successful_probes

        suspected_phantom_hexagons = self.db.query(func.count(GeographicAggregate.id)).filter(
            GeographicAggregate.phantom_coverage_status == "SUSPECTED_PHANTOM_COVERAGE"
        ).scalar() or 0

        active_contributors = self.db.query(func.count(Contributor.contributor_id)).filter(
            Contributor.status == "ACTIVE"
        ).scalar() or 0

        last_update = self.db.query(func.max(RadioMeasurement.received_at)).scalar() or 0

        return {
            "total_episodes": total_episodes,
            "successful_episodes": successful_probes,
            "failed_episodes": failed_probes,
            "suspected_phantom_hexagons": suspected_phantom_hexagons,
            "active_contributors": active_contributors,
            "last_data_update": last_update,
        }
