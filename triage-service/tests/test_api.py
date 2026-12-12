import json

import pytest
from fastapi.testclient import TestClient

from app.data import CATEGORIES, PRIORITIES, generate_dataset
from app.main import create_app
from app.model import METRICS_FILE, train_and_save


@pytest.fixture(scope="session")
def model_dir(tmp_path_factory):
    directory = tmp_path_factory.mktemp("model")
    train_and_save(directory, n_samples=3000)
    return directory


@pytest.fixture()
def client(model_dir):
    with TestClient(create_app(str(model_dir))) as test_client:
        yield test_client


def test_health_reports_model_version(client):
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "ok"
    assert response.json()["model_version"]


def test_predict_returns_valid_labels_and_probabilities(client):
    response = client.post("/predict", json={"title": "Refund", "description": "I was charged twice"})
    body = response.json()
    assert response.status_code == 200
    assert body["category"] in CATEGORIES
    assert body["priority"] in PRIORITIES
    assert 0.0 <= body["confidence"] <= 1.0
    assert body["confidence"] <= min(body["category_confidence"], body["priority_confidence"]) + 1e-9


def test_clear_billing_ticket_is_classified_as_billing(client):
    body = client.post("/predict", json={
        "title": "Invoice problem",
        "description": "I was charged twice on my invoice and need a refund for my payment",
    }).json()
    assert body["category"] == "BILLING"


def test_clear_outage_ticket_is_technical_and_not_low_priority(client):
    body = client.post("/predict", json={
        "title": "Production down",
        "description": "The app crashes with an error and all users are affected right now",
    }).json()
    assert body["category"] == "TECHNICAL"
    assert body["priority"] in {"HIGH", "URGENT"}


def test_empty_title_is_rejected(client):
    response = client.post("/predict", json={"title": "", "description": "x"})
    assert response.status_code == 422


def test_description_is_optional(client):
    response = client.post("/predict", json={"title": "How do I change my password?"})
    assert response.status_code == 200


def test_held_out_metrics_beat_chance_by_a_wide_margin(model_dir):
    metrics = json.loads((model_dir / METRICS_FILE).read_text())
    assert metrics["category"]["accuracy"] > 0.80   # chance = 0.25
    assert metrics["priority"]["accuracy"] > 0.55   # chance = 0.25 (noisy labels cap this)
    assert metrics["n_test"] > 0


def test_metrics_endpoint_exposes_training_metrics(client):
    body = client.get("/metrics").json()
    assert "category" in body and "priority" in body


def test_dataset_generation_is_deterministic_and_balanced():
    first = generate_dataset(500, seed=1)
    second = generate_dataset(500, seed=1)
    assert first == second
    counts = {c: sum(1 for r in first if r["category"] == c) for c in CATEGORIES}
    assert all(count > 60 for count in counts.values())
