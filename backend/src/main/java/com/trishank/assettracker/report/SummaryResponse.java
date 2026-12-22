package com.trishank.assettracker.report;

import java.util.List;
import java.util.Map;

/** Dashboard figures for maintenance managers. */
public record SummaryResponse(
        Map<String, Long> assetsByStatus,
        Map<String, Long> workOrdersByStatus,
        Map<String, Long> openWorkOrdersByPriority,
        long overdueWorkOrders,
        Double meanTimeToRepairHours,
        List<ProblemAsset> topProblemAssets
) {
}
