package com.trishank.assettracker.workorder;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Work order lifecycle as a small state machine:
 *
 *   OPEN -> IN_PROGRESS -> COMPLETED
 *     |          |  \
 *     |          |   -> OPEN (put back in the queue)
 *     +----------+-----> CANCELLED
 *
 * COMPLETED and CANCELLED are final.
 */
public enum WorkOrderStatus {
    OPEN, IN_PROGRESS, COMPLETED, CANCELLED;

    /** Statuses that still need work. */
    public static final List<WorkOrderStatus> ACTIVE_STATUSES = List.of(OPEN, IN_PROGRESS);

    public Set<WorkOrderStatus> allowedNext() {
        return switch (this) {
            case OPEN -> EnumSet.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(COMPLETED, OPEN, CANCELLED);
            case COMPLETED, CANCELLED -> EnumSet.noneOf(WorkOrderStatus.class);
        };
    }

    public boolean canMoveTo(WorkOrderStatus next) {
        return allowedNext().contains(next);
    }

    public boolean isActive() {
        return ACTIVE_STATUSES.contains(this);
    }
}
