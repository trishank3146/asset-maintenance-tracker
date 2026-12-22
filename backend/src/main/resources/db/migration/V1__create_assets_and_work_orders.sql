-- Asset Maintenance Tracker: initial schema (PostgreSQL), applied by Flyway

CREATE TABLE assets (
    id            BIGSERIAL     PRIMARY KEY,
    asset_tag     VARCHAR(30)   NOT NULL UNIQUE,
    name          VARCHAR(120)  NOT NULL,
    type          VARCHAR(30)   NOT NULL
        CHECK (type IN ('HVAC', 'ELECTRICAL', 'PLUMBING', 'ELEVATOR', 'FIRE_SAFETY', 'IT_EQUIPMENT', 'VEHICLE', 'OTHER')),
    location      VARCHAR(120)  NOT NULL,
    status        VARCHAR(30)   NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'UNDER_MAINTENANCE', 'RETIRED')),
    criticality   VARCHAR(10)   NOT NULL CHECK (criticality IN ('LOW', 'MEDIUM', 'HIGH')),
    install_date  DATE,
    created_at    TIMESTAMP     NOT NULL
);

CREATE TABLE work_orders (
    id            BIGSERIAL     PRIMARY KEY,
    asset_id      BIGINT        NOT NULL REFERENCES assets (id),   -- no cascade: history is kept
    title         VARCHAR(150)  NOT NULL,
    description   VARCHAR(2000),
    type          VARCHAR(20)   NOT NULL CHECK (type IN ('PREVENTIVE', 'CORRECTIVE', 'INSPECTION')),
    priority      VARCHAR(10)   NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    status        VARCHAR(20)   NOT NULL DEFAULT 'OPEN'
        CHECK (status IN ('OPEN', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    assigned_to   VARCHAR(100),
    due_date      DATE          NOT NULL,
    created_at    TIMESTAMP     NOT NULL,
    started_at    TIMESTAMP,
    completed_at  TIMESTAMP,
    CONSTRAINT completed_after_created CHECK (completed_at IS NULL OR completed_at >= created_at)
);

-- Indexes for the list filters and the asset -> work orders lookup
CREATE INDEX idx_work_orders_asset_id ON work_orders (asset_id);
CREATE INDEX idx_work_orders_status_due ON work_orders (status, due_date);
CREATE INDEX idx_assets_status ON assets (status);
