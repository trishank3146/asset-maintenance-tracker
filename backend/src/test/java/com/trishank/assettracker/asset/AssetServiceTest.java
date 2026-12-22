package com.trishank.assettracker.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

import com.trishank.assettracker.common.BusinessRuleException;
import com.trishank.assettracker.common.NotFoundException;
import com.trishank.assettracker.workorder.WorkOrderRepository;
import com.trishank.assettracker.workorder.WorkOrderStatus;

/** Unit tests for asset rules: unique tags, retiring, deleting. */
@ExtendWith(MockitoExtension.class)
class AssetServiceTest {

    @Mock
    private AssetRepository assets;

    @Mock
    private WorkOrderRepository workOrders;

    private AssetService service;

    @BeforeEach
    void setUp() {
        service = new AssetService(assets, workOrders, Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC));
    }

    private static AssetRequest request(String tag, AssetStatus status) {
        return new AssetRequest(tag, "Chiller", AssetType.HVAC, "Basement", Criticality.HIGH,
                LocalDate.of(2020, 1, 1), status);
    }

    private Asset stored() {
        Asset asset = new Asset("HVAC-0002", "Chiller", AssetType.HVAC, "Basement", Criticality.HIGH,
                LocalDate.of(2020, 1, 1), LocalDateTime.of(2026, 1, 1, 9, 0));
        asset.setId(2L);
        when(assets.findById(2L)).thenReturn(Optional.of(asset));
        return asset;
    }

    @Test
    void createNormalisesTagAndStartsActive() {
        when(assets.existsByAssetTagIgnoreCase("HVAC-0009")).thenReturn(false);
        when(assets.save(any(Asset.class))).thenAnswer(invocation -> {
            Asset saved = invocation.getArgument(0);
            saved.setId(9L);
            return saved;
        });

        AssetResponse created = service.create(request("  hvac-0009 ", null));

        assertEquals("HVAC-0009", created.assetTag());
        assertEquals(AssetStatus.ACTIVE, created.status());
        assertEquals(LocalDateTime.of(2026, 11, 23, 10, 0), created.createdAt());
    }

    @Test
    void duplicateTagIsRejected() {
        when(assets.existsByAssetTagIgnoreCase("HVAC-0002")).thenReturn(true);

        assertThrows(BusinessRuleException.class, () -> service.create(request("HVAC-0002", null)));
        verify(assets, never()).save(any());
    }

    @Test
    void cannotRetireAnAssetWithOpenWork() {
        stored();
        when(assets.existsByAssetTagIgnoreCaseAndIdNot("HVAC-0002", 2L)).thenReturn(false);
        when(workOrders.countByAssetIdAndStatusIn(eq(2L), any())).thenReturn(2L);

        assertThrows(BusinessRuleException.class, () -> service.update(2L, request("HVAC-0002", AssetStatus.RETIRED)));
    }

    @Test
    void canRetireAnAssetWithNoOpenWork() {
        Asset asset = stored();
        when(assets.existsByAssetTagIgnoreCaseAndIdNot("HVAC-0002", 2L)).thenReturn(false);
        when(workOrders.countByAssetIdAndStatusIn(2L, WorkOrderStatus.ACTIVE_STATUSES)).thenReturn(0L);

        service.update(2L, request("HVAC-0002", AssetStatus.RETIRED));

        assertEquals(AssetStatus.RETIRED, asset.getStatus());
    }

    @Test
    void underMaintenanceCannotBeSetByHand() {
        stored();
        when(assets.existsByAssetTagIgnoreCaseAndIdNot("HVAC-0002", 2L)).thenReturn(false);
        when(workOrders.countByAssetIdAndStatusIn(2L, WorkOrderStatus.ACTIVE_STATUSES)).thenReturn(0L);

        assertThrows(BusinessRuleException.class,
                () -> service.update(2L, request("HVAC-0002", AssetStatus.UNDER_MAINTENANCE)));
    }

    @Test
    void assetWithHistoryCannotBeDeleted() {
        Asset asset = stored();
        when(workOrders.existsByAssetId(2L)).thenReturn(true);

        assertThrows(BusinessRuleException.class, () -> service.delete(2L));
        verify(assets, never()).delete(asset);
    }

    @Test
    void unknownAssetIsNotFound() {
        when(assets.findById(404L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.get(404L));
    }
}
