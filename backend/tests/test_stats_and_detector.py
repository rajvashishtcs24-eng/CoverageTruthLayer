"""Test statistical credible intervals and phantom coverage detection rules."""
from app.services.statistics_service import StatisticsEngine
from app.services.phantom_detector import PhantomCoverageDetector


def test_statistics_engine_flat_prior():
    # 0 successes, 0 failures: Beta(1, 1) -> Mean = 0.5, CI: ~0.025 to ~0.975
    alpha, beta_param, mean_val, ci_lower, ci_upper = StatisticsEngine.calculate_posterior(0, 0)
    assert alpha == 1.0
    assert beta_param == 1.0
    assert abs(mean_val - 0.5) < 1e-4
    assert 0.02 < ci_lower < 0.03
    assert 0.97 < ci_upper < 0.98


def test_statistics_engine_high_success():
    # 9 successes, 1 failure: Beta(10, 2)
    alpha, beta_param, mean_val, ci_lower, ci_upper = StatisticsEngine.calculate_posterior(9, 1)
    assert alpha == 10.0
    assert beta_param == 2.0
    assert abs(mean_val - (10.0 / 12.0)) < 1e-4
    assert ci_lower < mean_val < ci_upper


def test_phantom_detector_suspected_phantom():
    # RSRP = -85 dBm (strong), 0 successes, 3 failures
    result = PhantomCoverageDetector.classify(
        median_rsrp=-85.0,
        successful_probes=0,
        failed_probes=3,
        endpoint_healthy=True,
        is_cellular=True,
    )
    assert result["status"] == "SUSPECTED_PHANTOM_COVERAGE"
    assert "Strong cellular signal" in result["reason"]
    assert "rules_evaluated" in result
    assert any(r["rule"] == "RULE_1_PHANTOM_COVERAGE" and r["fired"] for r in result["rules_evaluated"])


def test_phantom_detector_weak_signal():
    # RSRP = -115 dBm (weak), 0 successes, 3 failures
    result = PhantomCoverageDetector.classify(
        median_rsrp=-115.0,
        successful_probes=0,
        failed_probes=3,
        endpoint_healthy=True,
        is_cellular=True,
    )
    assert result["status"] == "WEAK_SIGNAL"


def test_phantom_detector_good_connectivity():
    # RSRP = -90 dBm, 10 successes, 0 failures
    result = PhantomCoverageDetector.classify(
        median_rsrp=-90.0,
        successful_probes=10,
        failed_probes=0,
        endpoint_healthy=True,
        is_cellular=True,
    )
    assert result["status"] == "GOOD_CONNECTIVITY"


def test_phantom_detector_degraded_connectivity():
    # 6 successes, 4 failures (60% success rate) -> Degraded
    result = PhantomCoverageDetector.classify(
        median_rsrp=-98.0,
        successful_probes=6,
        failed_probes=4,
        endpoint_healthy=True,
        is_cellular=True,
    )
    assert result["status"] == "DEGRADED_CONNECTIVITY"


def test_phantom_detector_insufficient_evidence():
    result = PhantomCoverageDetector.classify(
        median_rsrp=-80.0,
        successful_probes=1,
        failed_probes=0,
        endpoint_healthy=True,
        is_cellular=True,
    )
    assert result["status"] == "INSUFFICIENT_EVIDENCE"


def test_phantom_detector_endpoint_unreachable():
    result = PhantomCoverageDetector.classify(
        median_rsrp=-80.0,
        successful_probes=0,
        failed_probes=3,
        endpoint_healthy=False,
        is_cellular=True,
    )
    assert result["status"] in ("ENDPOINT_UNREACHABLE", "ENDPOINT_UNAVAILABLE")


def test_phantom_detector_wifi_transport():
    result = PhantomCoverageDetector.classify(
        median_rsrp=-80.0,
        successful_probes=0,
        failed_probes=3,
        endpoint_healthy=True,
        is_cellular=False,
    )
    assert result["status"] == "NON_CELLULAR_TRANSPORT"
