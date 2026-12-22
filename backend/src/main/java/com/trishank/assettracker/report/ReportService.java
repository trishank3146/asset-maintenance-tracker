package com.trishank.assettracker.report;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trishank.assettracker.asset.AssetRepository;
import com.trishank.assettracker.asset.AssetStatus;
import com.trishank.assettracker.workorder.WorkOrderPriority;
import com.trishank.assettracker.workorder.WorkOrderRepository;
import com.trishank.assettracker.workorder.WorkOrderSpecifications;
import com.trishank.assettracker.workorder.WorkOrderStatus;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private final AssetRepository assets;
    private final WorkOrderRepository workOrders;
    private final Clock clock;

    public ReportService(AssetRepository assets, WorkOrderRepository workOrders, Clock clock) {
        this.assets = assets;
        this.workOrders = workOrders;
        this.clock = clock;
    }

    public SummaryResponse summary() {
        Double mttr = workOrders.averageCorrectiveRepairHours();
        return new SummaryResponse(
                countsFor(AssetStatus.values(), assets.countByStatus()),
                countsFor(WorkOrderStatus.values(), workOrders.countByStatus()),
                countsFor(WorkOrderPriority.values(),
                        workOrders.countActiveByPriority(WorkOrderStatus.ACTIVE_STATUSES)),
                workOrders.count(WorkOrderSpecifications.overdue(true, LocalDate.now(clock))),
                mttr == null ? null : Math.round(mttr * 10) / 10.0,
                workOrders.topAssetsByCorrectiveWork().stream()
                        .map(row -> new ProblemAsset(row.getAssetTag(), row.getAssetName(), row.getCorrectiveCount()))
                        .toList());
    }

    /** Turn GROUP BY rows into a map with every enum value present (0 when missing). */
    private static Map<String, Long> countsFor(Enum<?>[] allValues, List<Object[]> rows) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Enum<?> value : allValues) {
            counts.put(value.name(), 0L);
        }
        for (Object[] row : rows) {
            counts.put(((Enum<?>) row[0]).name(), (Long) row[1]);
        }
        return counts;
    }
}
