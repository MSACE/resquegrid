package com.resquegrid.backend.dto;

import java.util.Map;

/**
 * Operational telemetry snapshot for the EOC dashboard and observability APIs.
 */
public record GridStatsDto(
        long totalIncidents,
        long assignedIncidents,
        long unassignedIncidents,
        long criticalIncidents,
        long highIncidents,
        long totalResponders,
        long availableResponders,
        long busyResponders,
        double unitUtilizationPercent,
        Map<String, Long> incidentsByCategory
) {
}
