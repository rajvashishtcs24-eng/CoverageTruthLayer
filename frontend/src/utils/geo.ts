import { cellToBoundary, isValidCell } from "h3-js";

export function getStatusColor(status: string): string {
  switch (status) {
    case "GOOD_CONNECTIVITY":
      return "#22c55e"; // Green
    case "DEGRADED_CONNECTIVITY":
      return "#eab308"; // Yellow
    case "SUSPECTED_PHANTOM_COVERAGE":
      return "#ef4444"; // Red
    case "WEAK_SIGNAL":
      return "#f97316"; // Orange
    case "NON_CELLULAR_TRANSPORT":
      return "#8b5cf6"; // Purple
    default:
      return "#64748b"; // Grey (Insufficient)
  }
}

export function hexagonToGeoJSONPolygon(h3Index: string): [number, number][] {
  try {
    if (!isValidCell(h3Index)) return [];
    return cellToBoundary(h3Index);
  } catch {
    return [];
  }
}
