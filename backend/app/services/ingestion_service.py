"""Ingestion orchestration service."""
import time
from typing import Dict, Any
from fastapi import HTTPException, status
from sqlalchemy.orm import Session
from app.config import settings
from app.schemas.measurement import BatchIngestRequest, BatchIngestResponse
from app.repositories.contributor_repo import ContributorRepository
from app.repositories.measurement_repo import MeasurementRepository
from app.services.aggregation_service import AggregationService
from app.models.radio_measurement import RadioMeasurement
from app.models.connectivity_probe import ConnectivityProbe


class IngestionService:
    def __init__(self, db: Session):
        self.db = db
        self.contributor_repo = ContributorRepository(db)
        self.measurement_repo = MeasurementRepository(db)
        self.aggregation_service = AggregationService(db)

    def process_batch(self, batch: BatchIngestRequest) -> BatchIngestResponse:
        server_now_ms = int(time.time() * 1000)
        incoming_count = len(batch.measurements) + len(batch.probes)

        # 1. Contributor tracking & lookup
        contributor = self.contributor_repo.get_or_create(batch.contributor_id)

        # 2. Rate limiting check (Day)
        if contributor.daily_measurement_count + incoming_count > settings.MAX_MEASUREMENTS_PER_CONTRIBUTOR_DAY:
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="RATE_LIMIT_EXCEEDED_DAY: Contributor exceeded daily quota of measurements",
            )

        # 3. Rate limiting check (Hour)
        one_hour_ago_ms = server_now_ms - 3600 * 1000
        hourly_radio = self.db.query(RadioMeasurement).filter(
            RadioMeasurement.contributor_id == batch.contributor_id,
            RadioMeasurement.received_at >= one_hour_ago_ms,
        ).count()
        hourly_probe = self.db.query(ConnectivityProbe).filter(
            ConnectivityProbe.contributor_id == batch.contributor_id,
            ConnectivityProbe.received_at >= one_hour_ago_ms,
        ).count()
        if hourly_radio + hourly_probe + incoming_count > settings.MAX_MEASUREMENTS_PER_CONTRIBUTOR_HOUR:
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="RATE_LIMIT_EXCEEDED_HOUR: Contributor exceeded hourly quota of measurements",
            )

        # 4. Insert measurements (idempotent deduplication by measurement_id)
        accepted_measurements = self.measurement_repo.insert_measurements(
            contributor_id=batch.contributor_id,
            measurements=batch.measurements,
            received_at_ms=server_now_ms,
        )

        # 5. Insert probes (idempotent deduplication by probe_id)
        accepted_probes = self.measurement_repo.insert_probes(
            contributor_id=batch.contributor_id,
            probes=batch.probes,
            received_at_ms=server_now_ms,
        )

        # Update contributor statistics with accepted records
        total_accepted = accepted_measurements + accepted_probes
        if total_accepted > 0:
            self.contributor_repo.increment_counts(batch.contributor_id, total_accepted)

        # 6. Trigger aggregation for touched hexagons
        touched_hexagons = set(m.h3_index_res9 for m in batch.measurements)
        for hex_id in touched_hexagons:
            self.aggregation_service.aggregate_hex(hex_id)

        rejected = incoming_count - total_accepted

        return BatchIngestResponse(
            batch_id=batch.batch_id,
            accepted_measurements=accepted_measurements,
            accepted_probes=accepted_probes,
            rejected_records=rejected,
            server_timestamp=server_now_ms,
            status="SUCCESS",
        )
