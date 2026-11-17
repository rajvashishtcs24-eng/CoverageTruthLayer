"""Explainable rule-based phantom coverage detector."""
from typing import Dict, Any, Optional, List
from app.config import settings


class PhantomCoverageDetector:
    """Classifies coverage quality and identifies suspected phantom coverage.

    Core rule for LTE phantom coverage:
    - RSRP >= PROVISIONAL_LTE_RSRP_THRESHOLD_DBM (default -95 dBm)
    - Repeated connectivity failures (probes failed >= 2 or failure rate < 0.5)
    - Target endpoint reported healthy
    - Verified cellular transport
    """

    @staticmethod
    def classify(
        median_rsrp: Optional[float],
        successful_probes: int,
        failed_probes: int,
        endpoint_healthy: bool = True,
        is_cellular: bool = True,
        min_probes_required: int = 2,
    ) -> Dict[str, Any]:
        total_probes = successful_probes + failed_probes
        success_rate = (successful_probes / total_probes) if total_probes > 0 else 0.0

        rules_evaluated: List[Dict[str, Any]] = []

        # Rule 0: Transport verification
        r0_fired = not is_cellular
        rules_evaluated.append({
            "rule": "RULE_0_CELLULAR_TRANSPORT",
            "fired": r0_fired,
            "description": "Excludes Wi-Fi or non-cellular observations from cellular quality aggregation",
            "input": {"is_cellular": is_cellular},
        })
        if r0_fired:
            return {
                "status": "NON_CELLULAR_TRANSPORT",
                "reason": "Transport is Wi-Fi or non-cellular; excluded from mobile coverage truth layer",
                "rules_evaluated": rules_evaluated,
                "metrics": {"is_cellular": is_cellular, "total_probes": total_probes},
            }

        # Rule 6: Server Unreachable / Ambiguous Server Fault
        r6_fired = not endpoint_healthy
        rules_evaluated.append({
            "rule": "RULE_6_SERVER_HEALTH",
            "fired": r6_fired,
            "description": "Suppresses phantom detection when target endpoint is degraded or unreachable",
            "input": {"endpoint_healthy": endpoint_healthy},
        })
        if r6_fired:
            return {
                "status": "ENDPOINT_UNREACHABLE",
                "reason": "Probe target server was unreachable or degraded; cannot evaluate cellular layer",
                "rules_evaluated": rules_evaluated,
                "metrics": {"endpoint_healthy": endpoint_healthy, "total_probes": total_probes},
            }

        # Rule 5: Insufficient Evidence (< min_probes_required)
        r5_fired = total_probes < min_probes_required
        rules_evaluated.append({
            "rule": "RULE_5_INSUFFICIENT_EVIDENCE",
            "fired": r5_fired,
            "description": f"Requires at least {min_probes_required} probe observations for statistical validity",
            "input": {"total_probes": total_probes, "min_required": min_probes_required},
        })
        if r5_fired:
            return {
                "status": "INSUFFICIENT_EVIDENCE",
                "reason": f"Only {total_probes} probe observation(s); minimum {min_probes_required} required for evaluation",
                "rules_evaluated": rules_evaluated,
                "metrics": {"total_probes": total_probes, "min_required": min_probes_required},
            }

        has_strong_signal = (
            median_rsrp is not None
            and median_rsrp >= settings.PROVISIONAL_LTE_RSRP_THRESHOLD_DBM
        )
        has_weak_signal = (
            median_rsrp is not None
            and median_rsrp < -110.0
        )

        # Rule 1: Suspected Phantom Coverage
        r1_fired = has_strong_signal and (failed_probes >= 2) and (success_rate < 0.5)
        rules_evaluated.append({
            "rule": "RULE_1_PHANTOM_COVERAGE",
            "fired": r1_fired,
            "description": f"Strong radio signal (RSRP >= {settings.PROVISIONAL_LTE_RSRP_THRESHOLD_DBM} dBm) coexisting with failure rate >= 50%",
            "input": {"median_rsrp": median_rsrp, "success_rate": success_rate, "failed_probes": failed_probes},
        })
        if r1_fired:
            return {
                "status": "SUSPECTED_PHANTOM_COVERAGE",
                "reason": (
                    f"Strong cellular signal (RSRP {median_rsrp:.1f} dBm >= {settings.PROVISIONAL_LTE_RSRP_THRESHOLD_DBM} dBm) "
                    f"coexists with repeated connectivity failures ({failed_probes}/{total_probes} probes failed)."
                ),
                "rules_evaluated": rules_evaluated,
                "metrics": {
                    "median_rsrp_dbm": median_rsrp,
                    "successful_probes": successful_probes,
                    "failed_probes": failed_probes,
                    "success_rate": success_rate,
                },
            }

        # Rule 4: Weak Signal / Expected Poor Coverage
        r4_fired = has_weak_signal and (success_rate < 0.5)
        rules_evaluated.append({
            "rule": "RULE_4_WEAK_SIGNAL",
            "fired": r4_fired,
            "description": "Connectivity failures align with weak cellular radio conditions (RSRP < -110 dBm)",
            "input": {"median_rsrp": median_rsrp, "success_rate": success_rate},
        })
        if r4_fired:
            return {
                "status": "WEAK_SIGNAL",
                "reason": f"Observed failures align with poor radio conditions (RSRP {median_rsrp:.1f} dBm < -110 dBm).",
                "rules_evaluated": rules_evaluated,
                "metrics": {
                    "median_rsrp_dbm": median_rsrp,
                    "successful_probes": successful_probes,
                    "failed_probes": failed_probes,
                    "success_rate": success_rate,
                },
            }

        # Rule 3: Good Coverage
        r3_fired = success_rate >= 0.8
        rules_evaluated.append({
            "rule": "RULE_3_GOOD_COVERAGE",
            "fired": r3_fired,
            "description": "High probe success rate (>= 80%) indicating reliable end-to-end data transfer",
            "input": {"success_rate": success_rate},
        })
        if r3_fired:
            return {
                "status": "GOOD_CONNECTIVITY",
                "reason": f"High probe success rate ({success_rate * 100:.1f}%) across observed episodes.",
                "rules_evaluated": rules_evaluated,
                "metrics": {
                    "median_rsrp_dbm": median_rsrp,
                    "successful_probes": successful_probes,
                    "failed_probes": failed_probes,
                    "success_rate": success_rate,
                },
            }

        # Rule 2: Degraded Coverage
        rules_evaluated.append({
            "rule": "RULE_2_DEGRADED_COVERAGE",
            "fired": True,
            "description": "Inconsistent connectivity (50% <= success rate < 80%) under moderate signal conditions",
            "input": {"success_rate": success_rate, "median_rsrp": median_rsrp},
        })
        return {
            "status": "DEGRADED_CONNECTIVITY",
            "reason": f"Inconsistent connectivity ({success_rate * 100:.1f}% success rate) under moderate signal conditions.",
            "rules_evaluated": rules_evaluated,
            "metrics": {
                "median_rsrp_dbm": median_rsrp,
                "successful_probes": successful_probes,
                "failed_probes": failed_probes,
                "success_rate": success_rate,
            },
        }
