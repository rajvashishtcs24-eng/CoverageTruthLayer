"""Measurement ingestion router."""
from fastapi import APIRouter, Depends, status
from sqlalchemy.orm import Session
from app.database import get_db
from app.schemas.measurement import BatchIngestRequest, BatchIngestResponse
from app.services.ingestion_service import IngestionService

router = APIRouter(prefix="/measurements", tags=["Measurements"])


@router.post("/batch", response_model=BatchIngestResponse, status_code=status.HTTP_202_ACCEPTED)
def ingest_batch(batch: BatchIngestRequest, db: Session = Depends(get_db)):
    """Ingests a batch of radio measurements and paired connectivity probes."""
    service = IngestionService(db)
    return service.process_batch(batch)
