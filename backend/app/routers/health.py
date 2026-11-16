"""Health and connectivity check endpoints."""
import time
from fastapi import APIRouter, Response, status
from app.config import settings

router = APIRouter(tags=["Health"])


@router.get("/health")
def get_health():
    """Health check endpoint for probe probers and backend monitoring."""
    return {
        "status": "HEALTHY",
        "service": settings.PROJECT_NAME,
        "version": settings.VERSION,
        "server_time_ms": int(time.time() * 1000),
    }


@router.get("/generate_204", status_code=status.HTTP_204_NO_CONTENT)
def generate_204():
    """Controlled 204 No Content probe endpoint for Android connectivity tests."""
    return Response(status_code=status.HTTP_204_NO_CONTENT)
