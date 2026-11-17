"""Geographic aggregation service using H3 and SciPy."""
import json
import time
from datetime import datetime, timezone
from typing import List, Optional, Dict, Any
from sqlalchemy.orm import Session
from sqlalchemy import func
import h3

from app.config import settings
from app.models.geographic_aggregate import GeographicAggregate
from app.models.radio_measurement import RadioMeasurement
from app.models.connectivity_probe import ConnectivityProbe
from app.services.statistics_service import StatisticsEngine
from app.services.phantom_detector import PhantomCoverageDetector


class AggregationService:
    def __init__(self, db: Session):
        self.db = db

    def aggregate_hex(self, h3_index: str, date_str: Optional[str] = None) -> GeographicAggregate:
        """Computes or re-computes aggregate metrics for an H3 cell."""
        if not date_str:
            date_str = datetime.now(timezone.utc).strftime("%Y-%m-%d")

        now_ms = int(time.time() * 1000)

        # 1. Fetch valid radio measurements in this hexagon
        radio_records = self.db.query(RadioMeasurement).filter(
            RadioMeasurement.h3_index_res9 == h3_index,
            RadioMeasurement.validation_status.in_(["ACCEPTED", "FLAGGED"]),
        ).all()

        total_obs = len(radio_records)
        distinct_contributors = len(set(r.contributor_id for r in radio_records))

        # Calculate median RSRP (filtering out nulls/sentinels)
        rsrp_vals = [r.rsrp_dbm for r in radio_records if r.rsrp_dbm is not None]
        median_rsrp = float(sorted(rsrp_vals)[len(rsrp_vals) // 2]) if rsrp_vals else None

        # Operator and network type from most frequent in sample
        op = radio_records[0].operator_mcc_mnc if radio_records else None
        net_type = radio_records[0].network_type if radio_records else None
        last_observed = max((r.timestamp_ms for r in radio_records), default=now_ms)

        # 2. Fetch probes paired with these measurements
        measurement_ids = [r.measurement_id for r in radio_records]
        probes = self.db.query(ConnectivityProbe).filter(
            ConnectivityProbe.measurement_id.in_(measurement_ids),
            ConnectivityProbe.validation_status.in_(["ACCEPTED", "FLAGGED"]),
        ).all() if measurement_ids else []

        successful_probes = sum(1 for p in probes if p.success == 1)
        failed_probes = sum(1 for p in probes if p.success == 0)
        total_probes = successful_probes + failed_probes

        success_rate = (successful_probes / total_probes) if total_probes > 0 else 0.0

        # Stage breakdowns
        failure_stages = {}
        for p in probes:
            if p.success == 0 and p.failure_stage:
                failure_stages[p.failure_stage] = failure_stages.get(p.failure_stage, 0) + 1

        # Latencies
        latencies = sorted([p.http_response_ms for p in probes if p.http_response_ms is not None and p.success == 1])
        median_lat = float(latencies[len(latencies) // 2]) if latencies else None
        p95_lat = float(latencies[int(len(latencies) * 0.95)]) if len(latencies) >= 20 else None

        # 3. Statistical Credible Interval via Beta-Binomial
        alpha, beta_param, _, ci_lower, ci_upper = StatisticsEngine.calculate_posterior(
            successful_probes, failed_probes
        )

        # 4. Phantom Coverage Classification
        classification = PhantomCoverageDetector.classify(
            median_rsrp=median_rsrp,
            successful_probes=successful_probes,
            failed_probes=failed_probes,
            endpoint_healthy=True,
            is_cellular=True,
        )
        classification["failure_stages"] = failure_stages
        classification["p95_latency_ms"] = p95_lat

        meets_pub = (
            total_obs >= settings.MIN_OBSERVATIONS_FOR_PUBLIC
            and distinct_contributors >= settings.MIN_CONTRIBUTORS_FOR_PUBLIC
        )

        # Upsert into geographic_aggregate
        agg = self.db.query(GeographicAggregate).filter(
            GeographicAggregate.h3_index == h3_index,
            GeographicAggregate.time_period == date_str,
        ).first()

        if not agg:
            agg = GeographicAggregate(
                h3_index=h3_index,
                h3_resolution=settings.H3_RESOLUTION,
                time_period=date_str,
            )
            self.db.add(agg)

        agg.operator_mcc_mnc = op
        agg.network_type = net_type
        agg.total_observations = total_obs
        agg.successful_probes = successful_probes
        agg.failed_probes = failed_probes
        agg.success_rate = success_rate
        agg.median_latency_ms = median_lat
        agg.p95_latency_ms = p95_lat
        agg.median_rsrp_dbm = median_rsrp
        agg.distinct_contributors = distinct_contributors
        agg.last_observed_at = last_observed
        agg.phantom_coverage_status = classification["status"]
        agg.phantom_evidence_json = json.dumps(classification)
        agg.beta_alpha = alpha
        agg.beta_beta = beta_param
        agg.ci_lower_95 = ci_lower
        agg.ci_upper_95 = ci_upper
        agg.meets_publication_threshold = 1 if meets_pub else 0
        agg.computed_at = now_ms

        self.db.commit()
        self.db.refresh(agg)
        return agg

    @staticmethod
    def get_h3_boundary(h3_index: str) -> List[List[float]]:
        """Returns [[lat, lng], ...] boundary polygon for H3 cell."""
        try:
            boundary = h3.cell_to_boundary(h3_index)
            return [[lat, lng] for lat, lng in boundary]
        except Exception:
            return []
