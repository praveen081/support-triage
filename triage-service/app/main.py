"""FastAPI wrapper around the triage model."""
from __future__ import annotations

import json
import logging
import os
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

from app.model import METRICS_FILE, MODEL_FILE, TriageModel, train_and_save

log = logging.getLogger("triage")


class PredictRequest(BaseModel):
    title: str = Field(min_length=1, max_length=200)
    description: str = Field(default="", max_length=4000)


class PredictResponse(BaseModel):
    category: str
    priority: str
    confidence: float
    category_confidence: float
    priority_confidence: float
    model_version: str


def create_app(model_dir: str | None = None) -> FastAPI:
    directory = Path(model_dir or os.getenv("MODEL_DIR", "models"))

    @asynccontextmanager
    async def lifespan(app: FastAPI):
        if not (directory / MODEL_FILE).exists():
            log.warning("No trained model in %s - training one now", directory)
            train_and_save(directory)
        app.state.model = TriageModel.load(directory)
        yield

    app = FastAPI(title="Ticket Triage Service", version="1.0.0", lifespan=lifespan)

    @app.get("/health")
    def health():
        return {"status": "ok", "model_version": app.state.model.version}

    @app.post("/predict", response_model=PredictResponse)
    def predict(request: PredictRequest):
        return app.state.model.predict(request.title, request.description)

    @app.get("/metrics")
    def metrics():
        path = directory / METRICS_FILE
        if not path.exists():
            raise HTTPException(status_code=404, detail="No metrics available")
        return json.loads(path.read_text(encoding="utf-8"))

    return app


app = create_app()
