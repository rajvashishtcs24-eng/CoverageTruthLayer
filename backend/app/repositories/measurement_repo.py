"""Repository for RadioMeasurement and ConnectivityProbe entities."""
import time
from typing import List, Set
from sqlalchemy.orm import Session
from app.models.radio_measurement import RadioMeasurement
from app.models.connectivity_probe import ConnectivityProbe
from app.schemas.measurement import RadioMeasurementIngest, ConnectivityProbeIngest


class MeasurementRepository:
    def __init__(self, db: Session):
        self.db = db

    def get_existing_measurement_ids(self, ids: List[str]) -> Set[str]:
        if not ids:
            return set()
        rows = self.db.query(RadioMeasurement.measurement_id).filter(
            RadioMeasurement.measurement_id.in_(ids)
        ).all()
        return {r[0] for r in rows}

    def get_existing_probe_ids(self, ids: List[str]) -> Set[str]:
        if not ids:
            return set()
        rows = self.db.query(ConnectivityProbe.probe_id).filter(
            ConnectivityProbe.probe_id.in_(ids)
        ).all()
        return {r[0] for r in rows}

    def insert_measurements(
        self,
        contributor_id: str,
        measurements: List[RadioMeasurementIngest],
        received_at_ms: int,
    ) -> int:
        if not measurements:
            return 0

        existing_ids = self.get_existing_measurement_ids([m.measurement_id for m in measurements])
        records_to_insert = []
        for m in measurements:
            if m.measurement_id in existing_ids:
                continue  # Idempotent deduplication

            records_to_insert.append(
                RadioMeasurement(
                    measurement_id=m.measurement_id,
                    session_id=m.session_id,
                    contributor_id=contributor_id,
                    received_at=received_at_ms,
                    timestamp_ms=m.timestamp_ms,
                    network_type=m.network_type,
                    operator_mcc_mnc=m.operator_mcc_mnc,
                    rsrp_dbm=m.rsrp_dbm,
                    rsrq_db=m.rsrq_db,
                    rssnr_db=m.rssnr_db,
                    ss_rsrp_dbm=m.ss_rsrp_dbm,
                    ss_rsrq_db=m.ss_rsrq_db,
                    ss_sinr_db=m.ss_sinr_db,
                    h3_index_res9=m.h3_index_res9,
                    location_accuracy_m=m.location_accuracy_m,
                    validation_status="ACCEPTED",
                )
            )

        if records_to_insert:
            self.db.add_all(records_to_insert)
            self.db.commit()

        return len(records_to_insert)

    def insert_probes(
        self,
        contributor_id: str,
        probes: List[ConnectivityProbeIngest],
        received_at_ms: int,
    ) -> int:
        if not probes:
            return 0

        existing_ids = self.get_existing_probe_ids([p.probe_id for p in probes])
        records_to_insert = []
        for p in probes:
            if p.probe_id in existing_ids:
                continue  # Idempotent deduplication

            records_to_insert.append(
                ConnectivityProbe(
                    probe_id=p.probe_id,
                    measurement_id=p.measurement_id,
                    contributor_id=contributor_id,
                    received_at=received_at_ms,
                    timestamp_ms=p.timestamp_ms,
                    target_endpoint=p.target_endpoint,
                    dns_duration_ms=p.dns_duration_ms,
                    tcp_duration_ms=p.tcp_duration_ms,
                    tls_duration_ms=p.tls_duration_ms,
                    http_response_ms=p.http_response_ms,
                    transfer_size_bytes=p.transfer_size_bytes,
                    http_status_code=p.http_status_code,
                    success=1 if p.success else 0,
                    failure_stage=p.failure_stage,
                    error_detail=p.error_detail,
                    server_health_at_probe="HEALTHY",
                    validation_status="ACCEPTED",
                )
            )

        if records_to_insert:
            self.db.add_all(records_to_insert)
            self.db.commit()

        return len(records_to_insert)
