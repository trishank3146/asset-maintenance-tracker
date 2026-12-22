package com.trishank.assettracker.workorder;

import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

/** Optional filters for the work order list. */
public final class WorkOrderSpecifications {

    private WorkOrderSpecifications() {
    }

    public static Specification<WorkOrder> hasStatus(WorkOrderStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<WorkOrder> hasPriority(WorkOrderPriority priority) {
        return (root, query, cb) -> priority == null ? null : cb.equal(root.get("priority"), priority);
    }

    public static Specification<WorkOrder> forAsset(Long assetId) {
        return (root, query, cb) -> assetId == null ? null : cb.equal(root.get("asset").get("id"), assetId);
    }

    /** Still active and past the due date. */
    public static Specification<WorkOrder> overdue(boolean onlyOverdue, LocalDate today) {
        return (root, query, cb) -> !onlyOverdue ? null : cb.and(
                root.get("status").in(WorkOrderStatus.ACTIVE_STATUSES),
                cb.lessThan(root.get("dueDate"), today));
    }
}
