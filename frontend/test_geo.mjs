import assert from "node:assert";
import { cellToBoundary, isValidCell } from "h3-js";

function getStatusColor(status) {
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

function hexagonToGeoJSONPolygon(h3Index) {
  try {
    if (!isValidCell(h3Index)) return [];
    return cellToBoundary(h3Index);
  } catch {
    return [];
  }
}

console.log("Running frontend unit tests...");

// 1. Color tests
assert.strictEqual(getStatusColor("GOOD_CONNECTIVITY"), "#22c55e");
assert.strictEqual(getStatusColor("DEGRADED_CONNECTIVITY"), "#eab308");
assert.strictEqual(getStatusColor("SUSPECTED_PHANTOM_COVERAGE"), "#ef4444");
assert.strictEqual(getStatusColor("WEAK_SIGNAL"), "#f97316");
assert.strictEqual(getStatusColor("NON_CELLULAR_TRANSPORT"), "#8b5cf6");
assert.strictEqual(getStatusColor("INSUFFICIENT_EVIDENCE"), "#64748b");
console.log("✓ getStatusColor passed all 6 state mappings");

// 2. H3 to polygon boundary tests
const hex = "893da11462fffff"; // Delhi / Campus Res 9
const boundary = hexagonToGeoJSONPolygon(hex);
assert.strictEqual(boundary.length, 6, "H3 resolution 9 cell must have 6 vertices");
for (const coord of boundary) {
  assert(Array.isArray(coord) && coord.length === 2, "Each vertex must be [lat, lng]");
  assert(coord[0] >= -90 && coord[0] <= 90, "Latitude must be within valid [-90, 90]");
  assert(coord[1] >= -180 && coord[1] <= 180, "Longitude must be within valid [-180, 180]");
}
console.log("✓ hexagonToGeoJSONPolygon verified 6-vertex polygon geometry");

// 3. Invalid H3 fallback
const invalidBoundary = hexagonToGeoJSONPolygon("invalid-h3");
assert.strictEqual(invalidBoundary.length, 0, "Invalid H3 must return empty array without crashing");
console.log("✓ invalid H3 index handled gracefully");

console.log("ALL FRONTEND TESTS PASSED!");
