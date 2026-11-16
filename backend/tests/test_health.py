"""Test health and probe endpoints."""


def test_health_check(client):
    response = client.get("/api/v1/health")
    assert response.status_code == 200
    data = response.json()
    assert data["status"] == "HEALTHY"
    assert "version" in data
    assert "server_time_ms" in data


def test_generate_204_probe(client):
    response = client.get("/api/v1/generate_204")
    assert response.status_code == 204
    assert response.text == ""
