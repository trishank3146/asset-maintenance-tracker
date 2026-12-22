package com.trishank.assettracker.workorder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Unit tests for the work order state machine. */
class WorkOrderStatusTest {

    @ParameterizedTest(name = "{0} -> {1} allowed = {2}")
    @CsvSource({
            "OPEN, IN_PROGRESS, true",
            "OPEN, CANCELLED, true",
            "OPEN, COMPLETED, false",
            "IN_PROGRESS, COMPLETED, true",
            "IN_PROGRESS, OPEN, true",
            "IN_PROGRESS, CANCELLED, true",
            "COMPLETED, OPEN, false",
            "COMPLETED, IN_PROGRESS, false",
            "CANCELLED, OPEN, false"
    })
    void transitions(WorkOrderStatus from, WorkOrderStatus to, boolean allowed) {
        assertEquals(allowed, from.canMoveTo(to));
    }

    @ParameterizedTest
    @EnumSource(value = WorkOrderStatus.class, names = {"COMPLETED", "CANCELLED"})
    void finalStatusesHaveNoNextStatus(WorkOrderStatus status) {
        assertTrue(status.allowedNext().isEmpty());
        assertFalse(status.isActive());
    }

    @Test
    void activeStatuses() {
        assertEquals(EnumSet.of(WorkOrderStatus.OPEN, WorkOrderStatus.IN_PROGRESS),
                EnumSet.copyOf(WorkOrderStatus.ACTIVE_STATUSES));
    }

    @Test
    void priorityDefaultsAndUrgency() {
        assertEquals(1, WorkOrderPriority.CRITICAL.defaultDaysToComplete());
        assertEquals(14, WorkOrderPriority.LOW.defaultDaysToComplete());
        assertTrue(WorkOrderPriority.HIGH.isUrgent());
        assertFalse(WorkOrderPriority.MEDIUM.isUrgent());
    }
}
