package com.trishank.assettracker.asset;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trishank.assettracker.common.BusinessRuleException;
import com.trishank.assettracker.common.NotFoundException;
import com.trishank.assettracker.workorder.WorkOrderRepository;
import com.trishank.assettracker.workorder.WorkOrderStatus;

@Service
@Transactional(readOnly = true)
public class AssetService {

    private final AssetRepository assets;
    private final WorkOrderRepository workOrders;
    private final Clock clock;

    public AssetService(AssetRepository assets, WorkOrderRepository workOrders, Clock clock) {
        this.assets = assets;
        this.workOrders = workOrders;
        this.clock = clock;
    }

    public List<AssetResponse> list(AssetType type, AssetStatus status, String search) {
        Specification<Asset> filter = Specification.allOf(
                AssetSpecifications.hasType(type),
                AssetSpecifications.hasStatus(status),
                AssetSpecifications.matches(search));
        Map<Long, Long> openCounts = openWorkOrderCounts();
        return assets.findAll(filter, Sort.by("assetTag")).stream()
                .map(a -> AssetResponse.from(a, openCounts.getOrDefault(a.getId(), 0L)))
                .toList();
    }

    public AssetResponse get(Long id) {
        Asset asset = find(id);
        return AssetResponse.from(asset, openWorkOrderCounts().getOrDefault(id, 0L));
    }

    @Transactional
    public AssetResponse create(AssetRequest request) {
        String tag = normaliseTag(request.assetTag());
        if (assets.existsByAssetTagIgnoreCase(tag)) {
            throw new BusinessRuleException("Asset tag " + tag + " already exists");
        }
        Asset asset = new Asset(tag, request.name().trim(), request.type(), request.location().trim(),
                request.criticality(), request.installDate(), LocalDateTime.now(clock));
        return AssetResponse.from(assets.save(asset), 0);
    }

    @Transactional
    public AssetResponse update(Long id, AssetRequest request) {
        Asset asset = find(id);
        String tag = normaliseTag(request.assetTag());
        if (assets.existsByAssetTagIgnoreCaseAndIdNot(tag, id)) {
            throw new BusinessRuleException("Asset tag " + tag + " already exists");
        }
        long open = workOrders.countByAssetIdAndStatusIn(id, WorkOrderStatus.ACTIVE_STATUSES);

        if (request.status() != null && request.status() != asset.getStatus()) {
            if (request.status() == AssetStatus.UNDER_MAINTENANCE) {
                throw new BusinessRuleException("UNDER_MAINTENANCE is set automatically by urgent work orders");
            }
            if (request.status() == AssetStatus.RETIRED && open > 0) {
                throw new BusinessRuleException("Cannot retire an asset with " + open + " open work order(s)");
            }
            asset.setStatus(request.status());
        }
        asset.setAssetTag(tag);
        asset.setName(request.name().trim());
        asset.setType(request.type());
        asset.setLocation(request.location().trim());
        asset.setCriticality(request.criticality());
        asset.setInstallDate(request.installDate());
        return AssetResponse.from(asset, open);
    }

    @Transactional
    public void delete(Long id) {
        Asset asset = find(id);
        if (workOrders.existsByAssetId(id)) {
            throw new BusinessRuleException("Asset has work order history; retire it instead of deleting");
        }
        assets.delete(asset);
    }

    Asset find(Long id) {
        return assets.findById(id).orElseThrow(() -> new NotFoundException("Asset " + id + " not found"));
    }

    private Map<Long, Long> openWorkOrderCounts() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : workOrders.countOpenByAsset(WorkOrderStatus.ACTIVE_STATUSES)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static String normaliseTag(String tag) {
        return tag.trim().toUpperCase(Locale.ROOT);
    }
}
