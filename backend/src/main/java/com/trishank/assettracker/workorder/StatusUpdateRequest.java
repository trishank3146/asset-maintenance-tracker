package com.trishank.assettracker.workorder;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body for moving a work order to a new status, optionally (re)assigning it. */
public record StatusUpdateRequest(
        @NotNull(message = "status is required")
        WorkOrderStatus status,

        @Size(max = 100, message = "assignedTo must be at most 100 characters")
        String assignedTo
) {
}
