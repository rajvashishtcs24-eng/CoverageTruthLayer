# Coverage Truth Layer — Backend Engine

FastAPI-powered ingestion and analysis engine for the Coverage Truth Layer.

## Tech Stack
- **Framework**: Python 3.14 + FastAPI
- **Database**: SQLite (SQLAlchemy ORM)
- **Validation**: Pydantic v2
- **Spatial Indexing**: Uber H3 (Res 9, avg edge ~200.8m)
- **Statistical Inference**: SciPy (Beta posterior, 95% credible intervals)

## Setup & Running Locally

1. Create and activate Python virtual environment:
   ```bash
   cd backend
   python -m venv .venv
   .venv\Scripts\activate   # On Windows
   # source .venv/bin/activate  # On Linux/macOS
   ```

2. Install dependencies:
   ```bash
   pip install -r requirements.txt
   ```

3. Run automated tests:
   ```bash
   pytest -v
   ```

4. Start development server:
   ```bash
   uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
   ```

5. Access interactive API documentation:
   - Swagger UI: `http://localhost:8000/docs`
   - ReDoc: `http://localhost:8000/redoc`
