package com.trishank.assettracker.asset;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** What the API returns for an asset (the entity itself is never exposed directly). */
public record AssetResponse(
        Long id,
        String assetTag,
        String name,
        AssetType type,
        String location,
        AssetStatus status,
        Criticality criticality,
        LocalDate installDate,
        LocalDateTime createdAt,
        long openWorkOrders
) {
    public static AssetResponse from(Asset asset, long openWorkOrders) {
        return new AssetResponse(asset.getId(), asset.getAssetTag(), asset.getName(), asset.getType(),
                asset.getLocation(), asset.getStatus(), asset.getCriticality(), asset.getInstallDate(),
                asset.getCreatedAt(), openWorkOrders);
    }
}
