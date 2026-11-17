"""Validation service enforcing data sanity, physical signal bounds, and movement speed."""
import time
from typing import Optional, Tuple, List, Dict
import h3
from sqlalchemy.orm import Session
from app.config import settings
from app.models.validation_event import ValidationEvent
from app.models.radio_measurement import RadioMeasurement
from app.schemas.measurement import RadioMeasurementIngest, ConnectivityProbeIngest


class ValidationService:
    VALIDATOR_VERSION = "1.0.0"

    def __init__(self, db: Session):
        self.db = db

    def validate_radio_measurement(
        self,
        measurement: RadioMeasurementIngest,
        contributor_id: str,
        server_now_ms: int,
        last_measurement: Optional[RadioMeasurement] = None,
    ) -> Tuple[str, Optional[str]]:
        """
        Validates a single radio measurement.
        Returns: (status: ACCEPTED | FLAGGED | EXCLUDED, reason: Optional[str])
        """
        # 1. Geography Check (H3 validity and resolution)
        try:
            if not h3.is_valid_cell(measurement.h3_index_res9):
                self._record_event(
                    target_id=measurement.measurement_id,
                    target_type="RADIO_MEASUREMENT",
                    event_type="INVALID_GEOGRAPHY",
                    new_status="EXCLUDED",
                    reason=f"H3 index {measurement.h3_index_res9} is not a valid cell",
                    timestamp_ms=server_now_ms,
                )
                return "EXCLUDED", "Invalid H3 cell index"

            res = h3.get_resolution(measurement.h3_index_res9)
            if res != settings.H3_RESOLUTION:
                self._record_event(
                    target_id=measurement.measurement_id,
                    target_type="RADIO_MEASUREMENT",
                    event_type="INVALID_GEOGRAPHY",
                    new_status="EXCLUDED",
                    reason=f"H3 resolution {res} does not match required resolution {settings.H3_RESOLUTION}",
                    timestamp_ms=server_now_ms,
                )
                return "EXCLUDED", f"H3 resolution mismatch: expected {settings.H3_RESOLUTION}, got {res}"
        except Exception as e:
            self._record_event(
                target_id=measurement.measurement_id,
                target_type="RADIO_MEASUREMENT",
                event_type="INVALID_GEOGRAPHY",
                new_status="EXCLUDED",
                reason=f"Failed to parse H3 index: {str(e)}",
                timestamp_ms=server_now_ms,
            )
            return "EXCLUDED", "Failed to parse H3 index"

        # 2. Timestamp Window Check (within 48 hours, not >5 min future)
        max_age_ms = 48 * 3600 * 1000
        max_future_ms = 5 * 60 * 1000
        age = server_now_ms - measurement.timestamp_ms
        if age > max_age_ms or age < -max_future_ms:
            reason = f"Timestamp age {age} ms is outside allowed 48h window or future-dated"
            self._record_event(
                target_id=measurement.measurement_id,
                target_type="RADIO_MEASUREMENT",
                event_type="TIMESTAMP_REPLAY",
                new_status="FLAGGED",
                reason=reason,
                timestamp_ms=server_now_ms,
            )
            return "FLAGGED", reason

        # 3. Physical Signal Range Checks
        if measurement.rsrp_dbm is not None:
            if measurement.rsrp_dbm < -140 or measurement.rsrp_dbm > -44:
                reason = f"LTE RSRP {measurement.rsrp_dbm} dBm outside physical bounds [-140, -44]"
                self._record_event(
                    target_id=measurement.measurement_id,
                    target_type="RADIO_MEASUREMENT",
                    event_type="IMPLAUSIBLE_SIGNAL",
                    new_status="FLAGGED",
                    reason=reason,
                    timestamp_ms=server_now_ms,
                )
                return "FLAGGED", reason

        if measurement.rsrq_db is not None:
            if measurement.rsrq_db < -20 or measurement.rsrq_db > -3:
                reason = f"LTE RSRQ {measurement.rsrq_db} dB outside physical bounds [-20, -3]"
                self._record_event(
                    target_id=measurement.measurement_id,
                    target_type="RADIO_MEASUREMENT",
                    event_type="IMPLAUSIBLE_SIGNAL",
                    new_status="FLAGGED",
                    reason=reason,
                    timestamp_ms=server_now_ms,
                )
                return "FLAGGED", reason

        if measurement.ss_rsrp_dbm is not None:
            if measurement.ss_rsrp_dbm < -156 or measurement.ss_rsrp_dbm > -31:
                reason = f"5G NR SS-RSRP {measurement.ss_rsrp_dbm} dBm outside physical bounds [-156, -31]"
                self._record_event(
                    target_id=measurement.measurement_id,
                    target_type="RADIO_MEASUREMENT",
                    event_type="IMPLAUSIBLE_SIGNAL",
                    new_status="FLAGGED",
                    reason=reason,
                    timestamp_ms=server_now_ms,
                )
                return "FLAGGED", reason

        # 4. Impossible Movement Check (> 200 km/h)
        if last_measurement and last_measurement.h3_index_res9 != measurement.h3_index_res9:
            dt_ms = measurement.timestamp_ms - last_measurement.timestamp_ms
            if dt_ms > 0:
                dt_hours = dt_ms / 3600000.0
                p1 = h3.cell_to_latlng(last_measurement.h3_index_res9)
                p2 = h3.cell_to_latlng(measurement.h3_index_res9)
                dist_km = h3.great_circle_distance(p1, p2, unit="km")
                speed_kmh = dist_km / dt_hours
                if speed_kmh > 200.0:
                    reason = f"Implied speed {speed_kmh:.1f} km/h between cells exceeds 200 km/h threshold"
                    self._record_event(
                        target_id=measurement.measurement_id,
                        target_type="RADIO_MEASUREMENT",
                        event_type="IMPOSSIBLE_MOVEMENT",
                        new_status="FLAGGED",
                        reason=reason,
                        timestamp_ms=server_now_ms,
                    )
                    return "FLAGGED", reason

        return "ACCEPTED", None

    def validate_probe(
        self,
        probe: ConnectivityProbeIngest,
        server_now_ms: int,
    ) -> Tuple[str, Optional[str]]:
        """
        Validates a single connectivity probe.
        Returns: (status: ACCEPTED | FLAGGED | EXCLUDED, reason: Optional[str])
        """
        # Timestamp Window Check
        max_age_ms = 48 * 3600 * 1000
        max_future_ms = 5 * 60 * 1000
        age = server_now_ms - probe.timestamp_ms
        if age > max_age_ms or age < -max_future_ms:
            reason = f"Probe timestamp age {age} ms is outside allowed 48h window"
            self._record_event(
                target_id=probe.probe_id,
                target_type="CONNECTIVITY_PROBE",
                event_type="TIMESTAMP_REPLAY",
                new_status="FLAGGED",
                reason=reason,
                timestamp_ms=server_now_ms,
            )
            return "FLAGGED", reason

        return "ACCEPTED", None

    def _record_event(
        self,
        target_id: str,
        target_type: str,
        event_type: str,
        new_status: str,
        reason: str,
        timestamp_ms: int,
        old_status: str = "ACCEPTED",
    ):
        event = ValidationEvent(
            target_id=target_id,
            target_type=target_type,
            event_type=event_type,
            old_status=old_status,
            new_status=new_status,
            reason=reason[:255],
            created_at=timestamp_ms,
            validator_version=self.VALIDATOR_VERSION,
        )
        self.db.add(event)
        self.db.commit()
