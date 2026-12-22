package com.trishank.assettracker.workorder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trishank.assettracker.asset.Asset;
import com.trishank.assettracker.asset.AssetRepository;
import com.trishank.assettracker.asset.AssetStatus;
import com.trishank.assettracker.asset.AssetType;
import com.trishank.assettracker.asset.Criticality;
import com.trishank.assettracker.common.BusinessRuleException;
import com.trishank.assettracker.common.NotFoundException;

/** Unit tests for work order business rules, with mocked repositories and a fixed clock. */
@ExtendWith(MockitoExtension.class)
class WorkOrderServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-23T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);

    @Mock
    private WorkOrderRepository workOrders;

    @Mock
    private AssetRepository assets;

    private WorkOrderService service;
    private Asset asset;

    @BeforeEach
    void setUp() {
        service = new WorkOrderService(workOrders, assets, Clock.fixed(NOW, ZoneOffset.UTC));
        asset = new Asset("HVAC-0001", "Rooftop air handler", AssetType.HVAC, "Roof", Criticality.HIGH,
                LocalDate.of(2020, 1, 1), LocalDateTime.of(2026, 1, 1, 9, 0));
        asset.setId(1L);
    }

    private void saveReturnsWithId() {
        when(workOrders.save(any(WorkOrder.class))).thenAnswer(invocation -> {
            WorkOrder saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });
    }

    private WorkOrder existing(WorkOrderType type, WorkOrderPriority priority, WorkOrderStatus status) {
        WorkOrder workOrder = new WorkOrder(asset, "Fix compressor", null, type, priority, "Ravi",
                TODAY.plusDays(1), LocalDateTime.of(2026, 11, 22, 8, 0));
        workOrder.setId(5L);
        workOrder.setStatus(status);
        when(workOrders.findById(5L)).thenReturn(Optional.of(workOrder));
        return workOrder;
    }

    @Test
    void urgentCorrectiveWorkPutsAssetUnderMaintenanceAndDefaultsDueDate() {
        when(assets.findById(1L)).thenReturn(Optional.of(asset));
        saveReturnsWithId();

        WorkOrderResponse created = service.create(new WorkOrderRequest(1L, " Compressor tripping ", null,
                WorkOrderType.CORRECTIVE, WorkOrderPriority.CRITICAL, null, null));

        assertEquals(10L, created.id());
        assertEquals("Compressor tripping", created.title());
        assertEquals(WorkOrderStatus.OPEN, created.status());
        assertEquals(TODAY.plusDays(1), created.dueDate());          // CRITICAL = 1 day
        assertEquals(AssetStatus.UNDER_MAINTENANCE, asset.getStatus());
    }

    @Test
    void preventiveWorkLeavesAssetActive() {
        when(assets.findById(1L)).thenReturn(Optional.of(asset));
        saveReturnsWithId();

        WorkOrderResponse created = service.create(new WorkOrderRequest(1L, "Filter change", null,
                WorkOrderType.PREVENTIVE, WorkOrderPriority.LOW, null, null));

        assertEquals(TODAY.plusDays(14), created.dueDate());         // LOW = 14 days
        assertEquals(AssetStatus.ACTIVE, asset.getStatus());
    }

    @Test
    void explicitDueDateIsKept() {
        when(assets.findById(1L)).thenReturn(Optional.of(asset));
        saveReturnsWithId();

        WorkOrderResponse created = service.create(new WorkOrderRequest(1L, "Inspection", null,
                WorkOrderType.INSPECTION, WorkOrderPriority.MEDIUM, null, TODAY.plusDays(30)));

        assertEquals(TODAY.plusDays(30), created.dueDate());
    }

    @Test
    void retiredAssetRejectsNewWork() {
        asset.setStatus(AssetStatus.RETIRED);
        when(assets.findById(1L)).thenReturn(Optional.of(asset));

        assertThrows(BusinessRuleException.class, () -> service.create(new WorkOrderRequest(1L, "Repair", null,
                WorkOrderType.CORRECTIVE, WorkOrderPriority.HIGH, null, null)));
        verify(workOrders, never()).save(any());
    }

    @Test
    void unknownAssetIsNotFound() {
        when(assets.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.create(new WorkOrderRequest(99L, "Repair", null,
                WorkOrderType.CORRECTIVE, WorkOrderPriority.HIGH, null, null)));
    }

    @Test
    void invalidTransitionIsRejected() {
        existing(WorkOrderType.PREVENTIVE, WorkOrderPriority.LOW, WorkOrderStatus.OPEN);

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.changeStatus(5L, new StatusUpdateRequest(WorkOrderStatus.COMPLETED, null)));
        assertTrue(error.getMessage().contains("OPEN to COMPLETED"));
    }

    @Test
    void startingWorkNeedsATechnician() {
        WorkOrder workOrder = existing(WorkOrderType.PREVENTIVE, WorkOrderPriority.LOW, WorkOrderStatus.OPEN);
        workOrder.setAssignedTo(null);

        assertThrows(BusinessRuleException.class,
                () -> service.changeStatus(5L, new StatusUpdateRequest(WorkOrderStatus.IN_PROGRESS, null)));
    }

    @Test
    void startingWorkRecordsStartTime() {
        existing(WorkOrderType.PREVENTIVE, WorkOrderPriority.LOW, WorkOrderStatus.OPEN);

        WorkOrderResponse started = service.changeStatus(5L,
                new StatusUpdateRequest(WorkOrderStatus.IN_PROGRESS, "Anita"));

        assertEquals(WorkOrderStatus.IN_PROGRESS, started.status());
        assertEquals("Anita", started.assignedTo());
        assertEquals(LocalDateTime.of(2026, 11, 23, 10, 0), started.startedAt());
    }

    @Test
    void completingTheLastUrgentJobReturnsAssetToService() {
        asset.setStatus(AssetStatus.UNDER_MAINTENANCE);
        existing(WorkOrderType.CORRECTIVE, WorkOrderPriority.CRITICAL, WorkOrderStatus.IN_PROGRESS);
        when(workOrders.countOtherUrgentCorrective(1L, 5L)).thenReturn(0L);

        WorkOrderResponse done = service.changeStatus(5L, new StatusUpdateRequest(WorkOrderStatus.COMPLETED, null));

        assertEquals(WorkOrderStatus.COMPLETED, done.status());
        assertNotNull(done.completedAt());
        assertEquals(AssetStatus.ACTIVE, asset.getStatus());
    }

    @Test
    void assetStaysUnderMaintenanceWhileOtherUrgentWorkIsOpen() {
        asset.setStatus(AssetStatus.UNDER_MAINTENANCE);
        existing(WorkOrderType.CORRECTIVE, WorkOrderPriority.HIGH, WorkOrderStatus.IN_PROGRESS);
        when(workOrders.countOtherUrgentCorrective(1L, 5L)).thenReturn(1L);

        service.changeStatus(5L, new StatusUpdateRequest(WorkOrderStatus.COMPLETED, null));

        assertEquals(AssetStatus.UNDER_MAINTENANCE, asset.getStatus());
    }

    @Test
    void puttingWorkBackInTheQueueClearsStartTime() {
        WorkOrder workOrder = existing(WorkOrderType.PREVENTIVE, WorkOrderPriority.LOW, WorkOrderStatus.IN_PROGRESS);
        workOrder.setStartedAt(LocalDateTime.of(2026, 11, 22, 9, 0));

        WorkOrderResponse reopened = service.changeStatus(5L, new StatusUpdateRequest(WorkOrderStatus.OPEN, null));

        assertEquals(WorkOrderStatus.OPEN, reopened.status());
        assertNull(reopened.startedAt());
    }

    @Test
    void overdueIsCalculatedFromTheClock() {
        WorkOrder workOrder = existing(WorkOrderType.PREVENTIVE, WorkOrderPriority.LOW, WorkOrderStatus.OPEN);
        workOrder.setDueDate(TODAY.minusDays(1));

        assertTrue(service.get(5L).overdue());
    }
}
