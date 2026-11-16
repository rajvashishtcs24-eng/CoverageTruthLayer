"""Explainable rule-based phantom coverage detector."""
from typing import Dict, Any, Optional
from app.config import settings


class PhantomCoverageDetector:
    """Classifies coverage quality and identifies suspected phantom coverage.

    Core rule for LTE phantom coverage:
    - RSRP >= PROVISIONAL_LTE_RSRP_THRESHOLD_DBM (default -95 dBm)
    - Repeated connectivity failures (probes failed >= 2 or failure rate > 0.5)
    - Endpoint was healthy
    - Cellular transport verified
    """

    @staticmethod
    def classify(
        median_rsrp: Optional[float],
        successful_probes: int,
        failed_probes: int,
        endpoint_healthy: bool = True,
        is_cellular: bool = True,
    ) -> Dict[str, Any]:
        total_probes = successful_probes + failed_probes

        if not is_cellular:
            return {
                "status": "NON_CELLULAR_TRANSPORT",
                "reason": "Transport is Wi-Fi or non-cellular; excluded from mobile coverage truth layer",
            }

        if not endpoint_healthy:
            return {
                "status": "ENDPOINT_UNAVAILABLE",
                "reason": "Probe target server was unreachable or degraded; cannot evaluate cellular layer",
            }

        if total_probes < 2:
            return {
                "status": "INSUFFICIENT_EVIDENCE",
                "reason": f"Only {total_probes} probe observation(s); minimum 2 required for local episode evaluation",
            }

        success_rate = successful_probes / total_probes if total_probes > 0 else 0.0

        # Check signal strength
        has_strong_signal = (
            median_rsrp is not None
            and median_rsrp >= settings.PROVISIONAL_LTE_RSRP_THRESHOLD_DBM
        )
        has_weak_signal = (
            median_rsrp is not None
            and median_rsrp < -110
        )

        if has_strong_signal and failed_probes >= 2 and success_rate < 0.5:
            return {
                "status": "SUSPECTED_PHANTOM_COVERAGE",
                "reason": (
                    f"Strong cellular signal (RSRP {median_rsrp:.1f} dBm >= {settings.PROVISIONAL_LTE_RSRP_THRESHOLD_DBM} dBm) "
                    f"coexists with repeated connectivity failures ({failed_probes}/{total_probes} probes failed)."
                ),
            }

        if has_weak_signal and success_rate < 0.5:
            return {
                "status": "WEAK_SIGNAL",
                "reason": f"Observed failures align with poor radio conditions (RSRP {median_rsrp:.1f} dBm < -110 dBm).",
            }

        if success_rate >= 0.8:
            return {
                "status": "GOOD_CONNECTIVITY",
                "reason": f"High probe success rate ({success_rate * 100:.1f}%) across observed episodes.",
            }

        return {
            "status": "DEGRADED_CONNECTIVITY",
            "reason": f"Inconsistent connectivity ({success_rate * 100:.1f}% success rate) under moderate signal conditions.",
        }
