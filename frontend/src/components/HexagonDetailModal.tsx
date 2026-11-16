import React from "react";
import { X } from "lucide-react";
import type { HexagonFeature } from "../types/api";

interface HexagonDetailModalProps {
  hexagon: HexagonFeature | null;
  onClose: () => void;
}

export const HexagonDetailModal: React.FC<HexagonDetailModalProps> = ({
  hexagon,
  onClose,
}) => {
  if (!hexagon) return null;

  return (
    <div style={{
      position: "fixed",
      top: 0,
      left: 0,
      right: 0,
      bottom: 0,
      backgroundColor: "rgba(0,0,0,0.6)",
      display: "flex",
      alignItems: "center",
      justifyContent: "center",
      zIndex: 2000,
      padding: "1rem"
    }}>
      <div style={{
        backgroundColor: "#1e293b",
        color: "#f8fafc",
        borderRadius: "0.75rem",
        border: "1px solid #334155",
        width: "100%",
        maxWidth: "500px",
        padding: "1.5rem",
        boxShadow: "0 20px 25px -5px rgba(0, 0, 0, 0.5)"
      }}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: "1rem" }}>
          <h3 style={{ margin: 0, fontSize: "1.1rem" }}>Hexagon {hexagon.h3_index}</h3>
          <button
            onClick={onClose}
            style={{ background: "none", border: "none", color: "#94a3b8", cursor: "pointer" }}
          >
            <X size={20} />
          </button>
        </div>

        <div style={{
          backgroundColor: "#0f172a",
          padding: "0.75rem",
          borderRadius: "0.5rem",
          marginBottom: "1rem",
          fontSize: "0.9rem"
        }}>
          <strong>Status: </strong>
          <span style={{ color: hexagon.phantom_coverage_status === "SUSPECTED_PHANTOM_COVERAGE" ? "#ef4444" : "#38bdf8" }}>
            {hexagon.phantom_coverage_status}
          </span>
        </div>

        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "0.75rem", fontSize: "0.85rem" }}>
          <div>
            <div style={{ color: "#94a3b8" }}>Operator (MCC-MNC)</div>
            <div style={{ fontWeight: 600 }}>{hexagon.operator_mcc_mnc || "Mixed / N/A"}</div>
          </div>
          <div>
            <div style={{ color: "#94a3b8" }}>Network Technology</div>
            <div style={{ fontWeight: 600 }}>{hexagon.network_type || "LTE"}</div>
          </div>
          <div>
            <div style={{ color: "#94a3b8" }}>Total Episodes</div>
            <div style={{ fontWeight: 600 }}>{hexagon.total_observations}</div>
          </div>
          <div>
            <div style={{ color: "#94a3b8" }}>Unique Contributors</div>
            <div style={{ fontWeight: 600 }}>{hexagon.distinct_contributors}</div>
          </div>
          <div>
            <div style={{ color: "#94a3b8" }}>Success Rate</div>
            <div style={{ fontWeight: 600 }}>{(hexagon.success_rate * 100).toFixed(1)}%</div>
          </div>
          <div>
            <div style={{ color: "#94a3b8" }}>95% Credible Interval</div>
            <div style={{ fontWeight: 600 }}>
              [{(hexagon.ci_lower_95 * 100).toFixed(1)}% – {(hexagon.ci_upper_95 * 100).toFixed(1)}%]
            </div>
          </div>
          <div>
            <div style={{ color: "#94a3b8" }}>Median RSRP</div>
            <div style={{ fontWeight: 600 }}>
              {hexagon.median_rsrp_dbm != null ? `${hexagon.median_rsrp_dbm} dBm` : "N/A"}
            </div>
          </div>
          <div>
            <div style={{ color: "#94a3b8" }}>Median Latency</div>
            <div style={{ fontWeight: 600 }}>
              {hexagon.median_latency_ms != null ? `${hexagon.median_latency_ms} ms` : "N/A"}
            </div>
          </div>
        </div>

        <div style={{ marginTop: "1.25rem", textAlign: "right" }}>
          <button
            onClick={onClose}
            style={{
              backgroundColor: "#334155",
              color: "#f8fafc",
              border: "none",
              padding: "0.5rem 1rem",
              borderRadius: "0.375rem",
              cursor: "pointer"
            }}
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};
