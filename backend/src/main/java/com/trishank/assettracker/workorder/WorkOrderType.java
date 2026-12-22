package com.trishank.assettracker.workorder;

public enum WorkOrderType {
    /** Planned, routine maintenance (e.g. quarterly filter change). */
    PREVENTIVE,
    /** Fixing something that is broken or failing. */
    CORRECTIVE,
    /** Routine check or inspection. */
    INSPECTION
}
