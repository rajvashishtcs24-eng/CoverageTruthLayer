"""Application configuration using Pydantic Settings."""
from typing import List
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    PROJECT_NAME: str = "Coverage Truth Layer API"
    VERSION: str = "0.1.0"
    API_V1_PREFIX: str = "/api/v1"

    # Database
    DATABASE_URL: str = "sqlite:///./truthlayer.db"

    # H3 Geographic Resolution
    # Official H3 Res 9: avg edge ~200.8m, avg area ~0.105 km²
    H3_RESOLUTION: int = 9

    # Privacy and Aggregation Thresholds
    MIN_OBSERVATIONS_FOR_PUBLIC: int = 5
    MIN_CONTRIBUTORS_FOR_PUBLIC: int = 3

    # Detection Thresholds
    PROVISIONAL_LTE_RSRP_THRESHOLD_DBM: int = -95
    PROVISIONAL_LTE_RSRQ_THRESHOLD_DB: int = -14
    SURVEY_PAIRING_WINDOW_SECONDS: int = 5

    # Rate Limiting
    MAX_MEASUREMENTS_PER_CONTRIBUTOR_DAY: int = 100
    MAX_MEASUREMENTS_PER_CONTRIBUTOR_HOUR: int = 50

    # CORS Configuration
    CORS_ORIGINS: List[str] = [
        "http://localhost:5173",
        "http://127.0.0.1:5173",
        "http://localhost:3000",
    ]

    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        case_sensitive=True,
        extra="ignore",
    )


settings = Settings()
