import type { MapSummaryResponse, DiagnosticsSummary, HexagonFeature } from "../types/api";

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || "http://localhost:8000/api/v1";

export async function fetchHealth(): Promise<{ status: string; version: string }> {
  const res = await fetch(`${API_BASE_URL}/health`);
  if (!res.ok) throw new Error(`Health check failed: ${res.statusText}`);
  return res.json();
}

export async function fetchMapSummary(includeInsufficient: boolean = false): Promise<MapSummaryResponse> {
  const url = `${API_BASE_URL}/map/summary?include_insufficient=${includeInsufficient}`;
  const res = await fetch(url);
  if (!res.ok) throw new Error(`Failed to fetch map summary: ${res.statusText}`);
  return res.json();
}

export async function fetchDiagnosticsSummary(): Promise<DiagnosticsSummary> {
  const res = await fetch(`${API_BASE_URL}/diagnostics/summary`);
  if (!res.ok) throw new Error(`Failed to fetch diagnostics: ${res.statusText}`);
  return res.json();
}

export async function fetchHexagonDetail(hexId: string): Promise<HexagonFeature> {
  const res = await fetch(`${API_BASE_URL}/map/hex/${hexId}`);
  if (!res.ok) throw new Error(`Failed to fetch hexagon detail: ${res.statusText}`);
  return res.json();
}
