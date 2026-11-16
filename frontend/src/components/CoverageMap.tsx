import React, { useEffect, useRef } from "react";
import L from "leaflet";
import type { HexagonFeature } from "../types/api";

interface CoverageMapProps {
  hexagons: HexagonFeature[];
  onSelectHexagon: (hex: HexagonFeature) => void;
}

export const CoverageMap: React.FC<CoverageMapProps> = ({
  hexagons,
  onSelectHexagon,
}) => {
  const mapContainerRef = useRef<HTMLDivElement>(null);
  const mapInstanceRef = useRef<L.Map | null>(null);
  const layerGroupRef = useRef<L.LayerGroup | null>(null);

  const getStatusColor = (status: string) => {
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
  };

  useEffect(() => {
    if (!mapContainerRef.current || mapInstanceRef.current) return;

    // Default center: Bangalore (college / campus latitude/longitude)
    const map = L.map(mapContainerRef.current).setView([12.9716, 77.5946], 13);
    mapInstanceRef.current = map;

    L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
    }).addTo(map);

    const layerGroup = L.layerGroup().addTo(map);
    layerGroupRef.current = layerGroup;

    return () => {
      map.remove();
      mapInstanceRef.current = null;
    };
  }, []);

  useEffect(() => {
    if (!layerGroupRef.current || !mapInstanceRef.current) return;

    layerGroupRef.current.clearLayers();

    if (hexagons.length === 0) return;

    const bounds = L.latLngBounds([]);

    hexagons.forEach((hex) => {
      if (hex.boundary && hex.boundary.length > 0) {
        const color = getStatusColor(hex.phantom_coverage_status);
        const polygon = L.polygon(hex.boundary as L.LatLngExpression[], {
          color: color,
          fillColor: color,
          fillOpacity: 0.5,
          weight: 2,
        });

        polygon.bindTooltip(`
          <strong>${hex.phantom_coverage_status}</strong><br/>
          Success Rate: ${(hex.success_rate * 100).toFixed(1)}%<br/>
          RSRP: ${hex.median_rsrp_dbm != null ? `${hex.median_rsrp_dbm} dBm` : "N/A"}<br/>
          Samples: ${hex.total_observations} (Contributors: ${hex.distinct_contributors})
        `);

        polygon.on("click", () => onSelectHexagon(hex));
        polygon.addTo(layerGroupRef.current!);

        hex.boundary.forEach(([lat, lng]) => bounds.extend([lat, lng]));
      }
    });

    if (bounds.isValid()) {
      mapInstanceRef.current.fitBounds(bounds, { padding: [40, 40], maxZoom: 15 });
    }
  }, [hexagons, onSelectHexagon]);

  return (
    <div style={{ position: "relative", width: "100%", height: "100%", minHeight: "450px" }}>
      <div ref={mapContainerRef} style={{ width: "100%", height: "100%", borderRadius: "0.5rem" }} />
      {/* Legend */}
      <div style={{
        position: "absolute",
        bottom: 20,
        right: 20,
        backgroundColor: "rgba(15, 23, 42, 0.9)",
        color: "#f8fafc",
        padding: "0.75rem 1rem",
        borderRadius: "0.5rem",
        fontSize: "0.75rem",
        zIndex: 1000,
        border: "1px solid #334155",
        boxShadow: "0 4px 6px -1px rgba(0, 0, 0, 0.5)"
      }}>
        <div style={{ fontWeight: 700, marginBottom: "0.5rem" }}>Coverage Status Legend</div>
        <div style={{ display: "flex", alignItems: "center", gap: "0.5rem", marginBottom: "0.25rem" }}>
          <span style={{ width: 12, height: 12, backgroundColor: "#22c55e", borderRadius: 2 }} />
          Good Connectivity
        </div>
        <div style={{ display: "flex", alignItems: "center", gap: "0.5rem", marginBottom: "0.25rem" }}>
          <span style={{ width: 12, height: 12, backgroundColor: "#eab308", borderRadius: 2 }} />
          Degraded Connectivity
        </div>
        <div style={{ display: "flex", alignItems: "center", gap: "0.5rem", marginBottom: "0.25rem" }}>
          <span style={{ width: 12, height: 12, backgroundColor: "#ef4444", borderRadius: 2 }} />
          Suspected Phantom Coverage
        </div>
        <div style={{ display: "flex", alignItems: "center", gap: "0.5rem", marginBottom: "0.25rem" }}>
          <span style={{ width: 12, height: 12, backgroundColor: "#f97316", borderRadius: 2 }} />
          Weak Signal
        </div>
        <div style={{ display: "flex", alignItems: "center", gap: "0.5rem" }}>
          <span style={{ width: 12, height: 12, backgroundColor: "#64748b", borderRadius: 2 }} />
          Insufficient Evidence
        </div>
      </div>
    </div>
  );
};
