package com.trishank.assettracker.workorder;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trishank.assettracker.asset.Asset;
import com.trishank.assettracker.asset.AssetRepository;
import com.trishank.assettracker.asset.AssetStatus;
import com.trishank.assettracker.common.BusinessRuleException;
import com.trishank.assettracker.common.NotFoundException;

/**
 * Business rules for work orders:
 * - no new work on a RETIRED asset
 * - due date defaults from the priority (CRITICAL 1 day ... LOW 14 days)
 * - status changes must follow the WorkOrderStatus state machine
 * - an urgent (HIGH/CRITICAL) corrective work order puts the asset UNDER_MAINTENANCE;
 *   when the last one is finished or cancelled, the asset goes back to ACTIVE
 */
@Service
@Transactional(readOnly = true)
public class WorkOrderService {

    /** Open work first, most urgent first, then nearest due date. */
    private static final Comparator<WorkOrder> QUEUE_ORDER = Comparator
            .comparing((WorkOrder w) -> !w.getStatus().isActive())
            .thenComparing(w -> w.getPriority().ordinal(), Comparator.reverseOrder())
            .thenComparing(WorkOrder::getDueDate)
            .thenComparing(WorkOrder::getId);

    private final WorkOrderRepository workOrders;
    private final AssetRepository assets;
    private final Clock clock;

    public WorkOrderService(WorkOrderRepository workOrders, AssetRepository assets, Clock clock) {
        this.workOrders = workOrders;
        this.assets = assets;
        this.clock = clock;
    }

    public List<WorkOrderResponse> list(WorkOrderStatus status, WorkOrderPriority priority, Long assetId,
                                        boolean onlyOverdue) {
        LocalDate today = LocalDate.now(clock);
        Specification<WorkOrder> filter = Specification.allOf(
                WorkOrderSpecifications.hasStatus(status),
                WorkOrderSpecifications.hasPriority(priority),
                WorkOrderSpecifications.forAsset(assetId),
                WorkOrderSpecifications.overdue(onlyOverdue, today));
        return workOrders.findAll(filter).stream()
                .sorted(QUEUE_ORDER)
                .map(w -> WorkOrderResponse.from(w, today))
                .toList();
    }

    public WorkOrderResponse get(Long id) {
        return WorkOrderResponse.from(find(id), LocalDate.now(clock));
    }

    @Transactional
    public WorkOrderResponse create(WorkOrderRequest request) {
        Asset asset = assets.findById(request.assetId())
                .orElseThrow(() -> new NotFoundException("Asset " + request.assetId() + " not found"));
        if (asset.getStatus() == AssetStatus.RETIRED) {
            throw new BusinessRuleException("Asset " + asset.getAssetTag() + " is retired; no new work orders allowed");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate dueDate = request.dueDate() != null
                ? request.dueDate()
                : now.toLocalDate().plusDays(request.priority().defaultDaysToComplete());

        WorkOrder workOrder = new WorkOrder(asset, request.title().trim(), trimToNull(request.description()),
                request.type(), request.priority(), trimToNull(request.assignedTo()), dueDate, now);

        if (isUrgentCorrective(workOrder)) {
            asset.setStatus(AssetStatus.UNDER_MAINTENANCE);
        }
        return WorkOrderResponse.from(workOrders.save(workOrder), now.toLocalDate());
    }

    @Transactional
    public WorkOrderResponse changeStatus(Long id, StatusUpdateRequest request) {
        WorkOrder workOrder = find(id);
        WorkOrderStatus current = workOrder.getStatus();
        WorkOrderStatus next = request.status();

        if (request.assignedTo() != null) {
            workOrder.setAssignedTo(trimToNull(request.assignedTo()));
        }
        if (next != current) {
            if (!current.canMoveTo(next)) {
                throw new BusinessRuleException("Cannot move a work order from " + current + " to " + next
                        + ". Allowed: " + current.allowedNext());
            }
            applyTransition(workOrder, next);
        }
        return WorkOrderResponse.from(workOrder, LocalDate.now(clock));
    }

    private void applyTransition(WorkOrder workOrder, WorkOrderStatus next) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (next == WorkOrderStatus.IN_PROGRESS && workOrder.getAssignedTo() == null) {
            throw new BusinessRuleException("Assign a technician before starting work");
        }
        workOrder.setStatus(next);
        switch (next) {
            case IN_PROGRESS -> workOrder.setStartedAt(now);
            case OPEN -> workOrder.setStartedAt(null);
            case COMPLETED, CANCELLED -> {
                workOrder.setCompletedAt(now);
                releaseAssetIfNoUrgentWorkLeft(workOrder);
            }
        }
    }

    /** Put the asset back in service when its last urgent corrective job is closed. */
    private void releaseAssetIfNoUrgentWorkLeft(WorkOrder closed) {
        Asset asset = closed.getAsset();
        if (asset.getStatus() == AssetStatus.UNDER_MAINTENANCE
                && workOrders.countOtherUrgentCorrective(asset.getId(), closed.getId()) == 0) {
            asset.setStatus(AssetStatus.ACTIVE);
        }
    }

    private WorkOrder find(Long id) {
        return workOrders.findById(id).orElseThrow(() -> new NotFoundException("Work order " + id + " not found"));
    }

    private static boolean isUrgentCorrective(WorkOrder w) {
        return w.getType() == WorkOrderType.CORRECTIVE && w.getPriority().isUrgent();
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
