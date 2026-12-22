package com.trishank.assettracker.asset;

import org.springframework.data.jpa.domain.Specification;

/** Optional filters for the asset list, combined only when a value is given. */
public final class AssetSpecifications {

    private AssetSpecifications() {
    }

    public static Specification<Asset> hasType(AssetType type) {
        return (root, query, cb) -> type == null ? null : cb.equal(root.get("type"), type);
    }

    public static Specification<Asset> hasStatus(AssetStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    /** Case-insensitive search in asset tag, name and location. */
    public static Specification<Asset> matches(String search) {
        return (root, query, cb) -> {
            if (search == null || search.isBlank()) {
                return null;
            }
            String pattern = "%" + search.trim().toLowerCase() + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("assetTag")), pattern),
                    cb.like(cb.lower(root.get("name")), pattern),
                    cb.like(cb.lower(root.get("location")), pattern));
        };
    }
}
