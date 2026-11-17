"""Unit and integration tests for ValidationService and Aggregation pipeline."""
import time
import uuid
import pytest
import h3
from app.services.validation_service import ValidationService
from app.schemas.measurement import RadioMeasurementIngest, ConnectivityProbeIngest
from app.models.validation_event import ValidationEvent
from app.models.radio_measurement import RadioMeasurement
from app.services.aggregation_service import AggregationService


def test_validation_valid_measurement(db_session):
    validator = ValidationService(db_session)
    now_ms = int(time.time() * 1000)
    # Valid H3 Res 9 index for New Delhi / Campus
    valid_hex = h3.latlng_to_cell(28.6139, 77.2090, 9)

    meas = RadioMeasurementIngest(
        measurement_id=str(uuid.uuid4()),
        session_id=str(uuid.uuid4()),
        timestamp_ms=now_ms - 5000,
        network_type="LTE",
        operator_mcc_mnc="40445",
        rsrp_dbm=-92,
        rsrq_db=-11,
        rssnr_db=None,
        h3_index_res9=valid_hex,
        location_accuracy_m=12.0,
    )

    status, reason = validator.validate_radio_measurement(meas, "contrib-1", now_ms)
    assert status == "ACCEPTED"
    assert reason is None


def test_validation_implausible_rsrp(db_session):
    validator = ValidationService(db_session)
    now_ms = int(time.time() * 1000)
    valid_hex = h3.latlng_to_cell(28.6139, 77.2090, 9)

    # RSRP below physical minimum (-140 dBm)
    meas = RadioMeasurementIngest(
        measurement_id=str(uuid.uuid4()),
        session_id=str(uuid.uuid4()),
        timestamp_ms=now_ms - 1000,
        network_type="LTE",
        rsrp_dbm=-145,
        h3_index_res9=valid_hex,
    )

    status, reason = validator.validate_radio_measurement(meas, "contrib-1", now_ms)
    assert status == "FLAGGED"
    assert "IMPLAUSIBLE_SIGNAL" or "outside physical bounds" in reason

    # Verify audit event logged
    event = db_session.query(ValidationEvent).filter(
        ValidationEvent.target_id == meas.measurement_id
    ).first()
    assert event is not None
    assert event.event_type == "IMPLAUSIBLE_SIGNAL"
    assert event.new_status == "FLAGGED"


def test_validation_invalid_h3_cell(db_session):
    validator = ValidationService(db_session)
    now_ms = int(time.time() * 1000)

    # Invalid H3 string
    meas = RadioMeasurementIngest(
        measurement_id=str(uuid.uuid4()),
        session_id=str(uuid.uuid4()),
        timestamp_ms=now_ms - 1000,
        network_type="LTE",
        h3_index_res9="invalid-h3-hex",
    )

    status, reason = validator.validate_radio_measurement(meas, "contrib-1", now_ms)
    assert status == "EXCLUDED"
    assert "Invalid H3 cell index" in reason

    event = db_session.query(ValidationEvent).filter(
        ValidationEvent.target_id == meas.measurement_id
    ).first()
    assert event is not None
    assert event.event_type == "INVALID_GEOGRAPHY"
    assert event.new_status == "EXCLUDED"


def test_validation_h3_resolution_mismatch(db_session):
    validator = ValidationService(db_session)
    now_ms = int(time.time() * 1000)
    # Res 7 index instead of Res 9
    res7_hex = h3.latlng_to_cell(28.6139, 77.2090, 7)

    meas = RadioMeasurementIngest(
        measurement_id=str(uuid.uuid4()),
        session_id=str(uuid.uuid4()),
        timestamp_ms=now_ms - 1000,
        network_type="LTE",
        h3_index_res9=res7_hex,
    )

    status, reason = validator.validate_radio_measurement(meas, "contrib-1", now_ms)
    assert status == "EXCLUDED"
    assert "resolution mismatch" in reason


def test_validation_impossible_movement(db_session):
    validator = ValidationService(db_session)
    now_ms = int(time.time() * 1000)

    # Delhi H3 hex
    delhi_hex = h3.latlng_to_cell(28.6139, 77.2090, 9)
    # Mumbai H3 hex (~1150 km away)
    mumbai_hex = h3.latlng_to_cell(19.0760, 72.8777, 9)

    first_meas = RadioMeasurement(
        measurement_id=str(uuid.uuid4()),
        session_id=str(uuid.uuid4()),
        contributor_id="contrib-teleport",
        received_at=now_ms - 60000,
        timestamp_ms=now_ms - 60000,
        network_type="LTE",
        h3_index_res9=delhi_hex,
        validation_status="ACCEPTED",
    )
    db_session.add(first_meas)
    db_session.commit()

    # Second measurement 60 seconds later in Mumbai! Implied velocity > 60,000 km/h!
    second_meas = RadioMeasurementIngest(
        measurement_id=str(uuid.uuid4()),
        session_id=str(uuid.uuid4()),
        timestamp_ms=now_ms,
        network_type="LTE",
        rsrp_dbm=-85,
        h3_index_res9=mumbai_hex,
    )

    status, reason = validator.validate_radio_measurement(
        second_meas,
        "contrib-teleport",
        now_ms,
        last_measurement=first_meas,
    )

    assert status == "FLAGGED"
    assert "exceeds 200 km/h" in reason

    event = db_session.query(ValidationEvent).filter(
        ValidationEvent.target_id == second_meas.measurement_id
    ).first()
    assert event is not None
    assert event.event_type == "IMPOSSIBLE_MOVEMENT"


def test_aggregation_pipeline_multiple_hexagons(db_session):
    agg_service = AggregationService(db_session)
    hex_1 = h3.latlng_to_cell(28.6139, 77.2090, 9)
    now_ms = int(time.time() * 1000)

    # Insert 3 radio measurements in hex_1
    for i in range(3):
        r = RadioMeasurement(
            measurement_id=f"meas-{i}",
            session_id="sess-agg",
            contributor_id=f"contrib-{i}",
            received_at=now_ms,
            timestamp_ms=now_ms - (i * 1000),
            network_type="LTE",
            operator_mcc_mnc="40445",
            rsrp_dbm=-90,
            h3_index_res9=hex_1,
            validation_status="ACCEPTED",
        )
        db_session.add(r)
    db_session.commit()

    agg = agg_service.aggregate_hex(hex_1)
    assert agg.h3_index == hex_1
    assert agg.total_observations == 3
    assert agg.distinct_contributors == 3
    assert agg.median_rsrp_dbm == -90.0
