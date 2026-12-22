package com.trishank.assettracker.workorder;

import java.time.LocalDate;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Body for creating a work order. If dueDate is left out, it is set from the priority. */
public record WorkOrderRequest(
        @NotNull(message = "assetId is required")
        @Positive(message = "assetId must be positive")
        Long assetId,

        @NotBlank(message = "title is required")
        @Size(max = 150, message = "title must be at most 150 characters")
        String title,

        @Size(max = 2000, message = "description must be at most 2000 characters")
        String description,

        @NotNull(message = "type is required")
        WorkOrderType type,

        @NotNull(message = "priority is required")
        WorkOrderPriority priority,

        @Size(max = 100, message = "assignedTo must be at most 100 characters")
        String assignedTo,

        @FutureOrPresent(message = "dueDate cannot be in the past")
        LocalDate dueDate
) {
}
