package com.trishank.assettracker.asset;

public enum AssetStatus {
    /** Working normally. */
    ACTIVE,
    /** Has an urgent corrective work order in progress. */
    UNDER_MAINTENANCE,
    /** Taken out of service; no new work orders allowed. */
    RETIRED
}
