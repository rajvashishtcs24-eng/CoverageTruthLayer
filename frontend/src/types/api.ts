export interface HexagonFeature {
  h3_index: string;
  h3_resolution: number;
  operator_mcc_mnc?: string;
  network_type?: string;
  total_observations: number;
  successful_probes: number;
  failed_probes: number;
  success_rate: number;
  ci_lower_95: number;
  ci_upper_95: number;
  median_latency_ms?: number;
  median_rsrp_dbm?: number;
  phantom_coverage_status: string;
  meets_publication_threshold: boolean;
  distinct_contributors: number;
  last_observed_at: number;
  boundary?: [number, number][];
}

export interface MapSummaryResponse {
  total_hexagons: number;
  hexagons: HexagonFeature[];
  last_updated: number;
}

export interface DiagnosticsSummary {
  total_episodes: number;
  successful_episodes: number;
  failed_episodes: number;
  suspected_phantom_hexagons: number;
  active_contributors: number;
  last_data_update: number;
}
