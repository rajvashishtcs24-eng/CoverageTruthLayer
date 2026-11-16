import React, { useState, useEffect } from "react";
import { Header } from "./components/Header";
import { MetricCard } from "./components/MetricCard";
import { CoverageMap } from "./components/CoverageMap";
import { HexagonDetailModal } from "./components/HexagonDetailModal";
import { fetchHealth, fetchMapSummary, fetchDiagnosticsSummary } from "./services/api";
import type { HexagonFeature, DiagnosticsSummary } from "./types/api";

export const App: React.FC = () => {
  const [backendStatus, setBackendStatus] = useState<"online" | "offline" | "checking">("checking");
  const [researchMode, setResearchMode] = useState<boolean>(true); // default true for solo research
  const [hexagons, setHexagons] = useState<HexagonFeature[]>([]);
  const [diagnostics, setDiagnostics] = useState<DiagnosticsSummary | null>(null);
  const [selectedHexagon, setSelectedHexagon] = useState<HexagonFeature | null>(null);

  const loadData = async () => {
    try {
      await fetchHealth();
      setBackendStatus("online");

      const [mapData, diagData] = await Promise.all([
        fetchMapSummary(researchMode),
        fetchDiagnosticsSummary(),
      ]);

      setHexagons(mapData.hexagons);
      setDiagnostics(diagData);
    } catch {
      setBackendStatus("offline");
    }
  };

  useEffect(() => {
    loadData();
    const interval = setInterval(loadData, 10000);
    return () => clearInterval(interval);
  }, [researchMode]);

  return (
    <div style={{ display: "flex", flexDirection: "column", height: "100vh", backgroundColor: "#0f172a" }}>
      <Header
        backendStatus={backendStatus}
        researchMode={researchMode}
        onToggleResearchMode={() => setResearchMode(!researchMode)}
      />

      <main style={{ flex: 1, display: "flex", flexDirection: "column", padding: "1.5rem", gap: "1.5rem", overflowY: "auto" }}>
        {/* KPI Summary Cards */}
        <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(180px, 1fr))", gap: "1rem" }}>
          <MetricCard
            label="Total Episodes"
            value={diagnostics ? diagnostics.total_episodes : "—"}
            subtext="Validated measurements"
            badgeColor="#38bdf8"
          />
          <MetricCard
            label="Successful Probes"
            value={diagnostics ? diagnostics.successful_episodes : "—"}
            subtext="Verified internet access"
            badgeColor="#22c55e"
          />
          <MetricCard
            label="Failed Probes"
            value={diagnostics ? diagnostics.failed_episodes : "—"}
            subtext="Repeated probe timeouts/drops"
            badgeColor="#f97316"
          />
          <MetricCard
            label="Suspected Phantom Cells"
            value={diagnostics ? diagnostics.suspected_phantom_hexagons : "—"}
            subtext="Strong signal + repeated failure"
            badgeColor="#ef4444"
          />
          <MetricCard
            label="Contributors"
            value={diagnostics ? diagnostics.active_contributors : "—"}
            subtext="Active reporting devices"
            badgeColor="#a855f7"
          />
        </div>

        {/* Map Container */}
        <div style={{ flex: 1, minHeight: "450px", borderRadius: "0.5rem", overflow: "hidden", border: "1px solid #334155" }}>
          <CoverageMap
            hexagons={hexagons}
            onSelectHexagon={(hex) => setSelectedHexagon(hex)}
          />
        </div>
      </main>

      <HexagonDetailModal
        hexagon={selectedHexagon}
        onClose={() => setSelectedHexagon(null)}
      />
    </div>
  );
};

export default App;
