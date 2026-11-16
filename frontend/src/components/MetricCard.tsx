import React from "react";

interface MetricCardProps {
  label: string;
  value: string | number;
  subtext?: string;
  badgeColor?: string;
}

export const MetricCard: React.FC<MetricCardProps> = ({
  label,
  value,
  subtext,
  badgeColor = "#38bdf8",
}) => {
  return (
    <div style={{
      backgroundColor: "#1e293b",
      padding: "1rem 1.25rem",
      borderRadius: "0.5rem",
      border: "1px solid #334155",
      color: "#f8fafc",
      minWidth: "160px"
    }}>
      <div style={{ fontSize: "0.8rem", color: "#94a3b8", textTransform: "uppercase", letterSpacing: "0.05em" }}>
        {label}
      </div>
      <div style={{ fontSize: "1.75rem", fontWeight: 700, margin: "0.25rem 0", color: badgeColor }}>
        {value}
      </div>
      {subtext && <div style={{ fontSize: "0.75rem", color: "#64748b" }}>{subtext}</div>}
    </div>
  );
};
