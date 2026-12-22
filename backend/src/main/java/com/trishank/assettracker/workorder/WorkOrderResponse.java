package com.trishank.assettracker.workorder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

public record WorkOrderResponse(
        Long id,
        Long assetId,
        String assetTag,
        String assetName,
        String title,
        String description,
        WorkOrderType type,
        WorkOrderPriority priority,
        WorkOrderStatus status,
        Set<WorkOrderStatus> allowedNextStatuses,
        String assignedTo,
        LocalDate dueDate,
        boolean overdue,
        LocalDateTime createdAt,
        LocalDateTime startedAt,
        LocalDateTime completedAt
) {
    public static WorkOrderResponse from(WorkOrder w, LocalDate today) {
        return new WorkOrderResponse(w.getId(), w.getAsset().getId(), w.getAsset().getAssetTag(),
                w.getAsset().getName(), w.getTitle(), w.getDescription(), w.getType(), w.getPriority(),
                w.getStatus(), w.getStatus().allowedNext(), w.getAssignedTo(), w.getDueDate(),
                w.isOverdue(today), w.getCreatedAt(), w.getStartedAt(), w.getCompletedAt());
    }
}
