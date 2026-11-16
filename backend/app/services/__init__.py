"""Service layer package."""
from app.services.statistics_service import StatisticsEngine
from app.services.phantom_detector import PhantomCoverageDetector
from app.services.aggregation_service import AggregationService
from app.services.ingestion_service import IngestionService

__all__ = [
    "StatisticsEngine",
    "PhantomCoverageDetector",
    "AggregationService",
    "IngestionService",
]
