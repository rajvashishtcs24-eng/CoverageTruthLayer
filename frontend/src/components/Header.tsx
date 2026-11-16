import React from "react";
import { Radio } from "lucide-react";

interface HeaderProps {
  backendStatus: "online" | "offline" | "checking";
  researchMode: boolean;
  onToggleResearchMode: () => void;
}

export const Header: React.FC<HeaderProps> = ({
  backendStatus,
  researchMode,
  onToggleResearchMode,
}) => {
  return (
    <header style={{
      display: "flex",
      alignItems: "center",
      justifyContent: "space-between",
      padding: "1rem 2rem",
      backgroundColor: "#1e293b",
      color: "#f8fafc",
      borderBottom: "1px solid #334155"
    }}>
      <div style={{ display: "flex", alignItems: "center", gap: "0.75rem" }}>
        <Radio size={28} color="#38bdf8" />
        <div>
          <h1 style={{ fontSize: "1.25rem", margin: 0, fontWeight: 700 }}>Coverage Truth Layer</h1>
          <p style={{ fontSize: "0.8rem", margin: 0, color: "#94a3b8" }}>
            Measuring the Gap Between Mobile Signal and Usable Connectivity
          </p>
        </div>
      </div>

      <div style={{ display: "flex", alignItems: "center", gap: "1.5rem" }}>
        <label style={{ display: "flex", alignItems: "center", gap: "0.5rem", fontSize: "0.85rem", cursor: "pointer" }}>
          <input
            type="checkbox"
            checked={researchMode}
            onChange={onToggleResearchMode}
          />
          Internal Research View (All Data)
        </label>

        <div style={{ display: "flex", alignItems: "center", gap: "0.5rem", fontSize: "0.85rem" }}>
          <span
            style={{
              width: 10,
              height: 10,
              borderRadius: "50%",
              backgroundColor:
                backendStatus === "online" ? "#22c55e" : backendStatus === "checking" ? "#eab308" : "#ef4444",
            }}
          />
          <span>API: {backendStatus.toUpperCase()}</span>
        </div>
      </div>
    </header>
  );
};
