package com.trishank.assettracker.workorder;

/** Priority, with the default number of days allowed to finish the work. */
public enum WorkOrderPriority {
    LOW(14), MEDIUM(7), HIGH(3), CRITICAL(1);

    private final int defaultDaysToComplete;

    WorkOrderPriority(int defaultDaysToComplete) {
        this.defaultDaysToComplete = defaultDaysToComplete;
    }

    public int defaultDaysToComplete() {
        return defaultDaysToComplete;
    }

    public boolean isUrgent() {
        return this == HIGH || this == CRITICAL;
    }
}
