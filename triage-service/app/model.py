"""Training, evaluation and inference for the ticket triage model."""
from __future__ import annotations

import json
from pathlib import Path

import joblib
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, classification_report, f1_score
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline

from app.data import generate_dataset

MODEL_VERSION = "tfidf-logreg-1"
MODEL_FILE = "model.joblib"
METRICS_FILE = "metrics.json"


def _make_pipeline() -> Pipeline:
    return Pipeline([
        ("tfidf", TfidfVectorizer(ngram_range=(1, 2), min_df=2, sublinear_tf=True)),
        ("clf", LogisticRegression(max_iter=1000, C=3.0)),
    ])


def _evaluate(pipeline: Pipeline, x_test, y_test) -> dict:
    predictions = pipeline.predict(x_test)
    return {
        "accuracy": round(float(accuracy_score(y_test, predictions)), 4),
        "macro_f1": round(float(f1_score(y_test, predictions, average="macro")), 4),
        "per_class": classification_report(y_test, predictions, output_dict=True, zero_division=0),
    }


def train_and_save(model_dir: str | Path, n_samples: int = 6000, seed: int = 42) -> dict:
    """Train two classifiers (category, priority) on a held-out split, save them, return metrics."""
    model_dir = Path(model_dir)
    model_dir.mkdir(parents=True, exist_ok=True)

    rows = generate_dataset(n_samples=n_samples, seed=seed)
    texts = [r["text"] for r in rows]

    # Stratify on category; the same split is reused for the priority model.
    train_idx, test_idx = train_test_split(
        range(len(rows)), test_size=0.2, random_state=seed, stratify=[r["category"] for r in rows])
    x_train = [texts[i] for i in train_idx]
    x_test = [texts[i] for i in test_idx]

    models, metrics = {}, {
        "dataset": "synthetic (see app/data.py)",
        "model_version": MODEL_VERSION,
        "n_train": len(x_train),
        "n_test": len(x_test),
    }
    for target in ("category", "priority"):
        y = [r[target] for r in rows]
        y_train = [y[i] for i in train_idx]
        y_test = [y[i] for i in test_idx]
        pipeline = _make_pipeline().fit(x_train, y_train)
        models[target] = pipeline
        metrics[target] = _evaluate(pipeline, x_test, y_test)

    joblib.dump({"models": models, "version": MODEL_VERSION}, model_dir / MODEL_FILE)
    (model_dir / METRICS_FILE).write_text(json.dumps(metrics, indent=2), encoding="utf-8")
    return metrics


class TriageModel:
    """Loads the saved pipelines and turns raw ticket text into a prediction."""

    def __init__(self, models: dict, version: str):
        self._models = models
        self.version = version

    @classmethod
    def load(cls, model_dir: str | Path) -> "TriageModel":
        bundle = joblib.load(Path(model_dir) / MODEL_FILE)
        return cls(bundle["models"], bundle["version"])

    def predict(self, title: str, description: str) -> dict:
        text = f"{title}. {description}".strip()
        category, category_conf = self._top(self._models["category"], text)
        priority, priority_conf = self._top(self._models["priority"], text)
        return {
            "category": category,
            "priority": priority,
            "category_confidence": round(category_conf, 4),
            "priority_confidence": round(priority_conf, 4),
            # The weakest of the two: a ticket is only as trustworthy as its least certain label.
            "confidence": round(min(category_conf, priority_conf), 4),
            "model_version": self.version,
        }

    @staticmethod
    def _top(pipeline: Pipeline, text: str) -> tuple[str, float]:
        probabilities = pipeline.predict_proba([text])[0]
        best = int(probabilities.argmax())
        return str(pipeline.classes_[best]), float(probabilities[best])
