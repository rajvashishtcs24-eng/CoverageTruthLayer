"""Ingestion orchestration service."""
import time
from typing import Dict, Any
from sqlalchemy.orm import Session
from app.schemas.measurement import BatchIngestRequest, BatchIngestResponse
from app.repositories.contributor_repo import ContributorRepository
from app.repositories.measurement_repo import MeasurementRepository
from app.services.aggregation_service import AggregationService


class IngestionService:
    def __init__(self, db: Session):
        self.db = db
        self.contributor_repo = ContributorRepository(db)
        self.measurement_repo = MeasurementRepository(db)
        self.aggregation_service = AggregationService(db)

    def process_batch(self, batch: BatchIngestRequest) -> BatchIngestResponse:
        server_now_ms = int(time.time() * 1000)

        # 1. Contributor tracking
        self.contributor_repo.get_or_create(batch.contributor_id)

        # 2. Insert measurements
        accepted_measurements = self.measurement_repo.insert_measurements(
            contributor_id=batch.contributor_id,
            measurements=batch.measurements,
            received_at_ms=server_now_ms,
        )

        # 3. Insert probes
        accepted_probes = self.measurement_repo.insert_probes(
            contributor_id=batch.contributor_id,
            probes=batch.probes,
            received_at_ms=server_now_ms,
        )

        # Update contributor statistics
        total_records = accepted_measurements + accepted_probes
        self.contributor_repo.increment_counts(batch.contributor_id, total_records)

        # 4. Trigger aggregation for touched hexagons
        touched_hexagons = set(m.h3_index_res9 for m in batch.measurements)
        for hex_id in touched_hexagons:
            self.aggregation_service.aggregate_hex(hex_id)

        total_incoming = len(batch.measurements) + len(batch.probes)
        rejected = total_incoming - total_records

        return BatchIngestResponse(
            batch_id=batch.batch_id,
            accepted_measurements=accepted_measurements,
            accepted_probes=accepted_probes,
            rejected_records=rejected,
            server_timestamp=server_now_ms,
            status="SUCCESS",
        )
