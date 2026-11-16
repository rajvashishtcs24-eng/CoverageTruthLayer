"""API Routers package."""
from app.routers.health import router as health_router
from app.routers.measurements import router as measurements_router
from app.routers.map import router as map_router
from app.routers.diagnostics import router as diagnostics_router

__all__ = [
    "health_router",
    "measurements_router",
    "map_router",
    "diagnostics_router",
]
