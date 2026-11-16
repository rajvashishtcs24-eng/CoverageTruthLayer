# Coverage Truth Layer — Frontend Dashboard

Interactive geographic coverage quality map and diagnostics dashboard built with React, TypeScript, Vite, and Leaflet.

## Features
- **Coverage Truth Map**: Renders Uber H3 hexagons with color-coded phantom coverage classifications.
- **KPI Summary**: Real-time episode counts, probe success rates, and suspected phantom hotspots.
- **Research View Toggle**: Switch between public threshold view (≥5 samples, ≥3 contributors) and internal research view (all collected observations).
- **Hexagon Detail Modal**: Deep dive into individual cell statistics, credible intervals, and failure breakdowns.

## Tech Stack
- React 19 + TypeScript
- Vite
- Leaflet (OpenStreetMap tiles + H3 polygon overlays)
- Lucide React icons

## Setup & Running Locally

1. Install dependencies:
   ```bash
   cd frontend
   npm install
   ```

2. Build production assets:
   ```bash
   npm run build
   ```

3. Start development server:
   ```bash
   npm run dev
   ```
   Dashboard opens at `http://localhost:5173`.
