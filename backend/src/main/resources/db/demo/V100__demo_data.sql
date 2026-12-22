-- Sample data for the "demo" profile only (not used by tests or production)
INSERT INTO assets (asset_tag, name, type, location, status, criticality, install_date, created_at) VALUES
  ('HVAC-0001', 'Rooftop air handler A', 'HVAC', 'Building 1 - Roof', 'UNDER_MAINTENANCE', 'HIGH', DATE '2019-04-12', NOW() - INTERVAL '90 days'),
  ('HVAC-0002', 'Chiller unit 2', 'HVAC', 'Building 1 - Basement', 'ACTIVE', 'HIGH', DATE '2020-08-01', NOW() - INTERVAL '90 days'),
  ('ELEV-0001', 'Passenger elevator 1', 'ELEVATOR', 'Building 2 - Core', 'ACTIVE', 'HIGH', DATE '2015-02-20', NOW() - INTERVAL '90 days'),
  ('GEN-0001', 'Backup diesel generator', 'ELECTRICAL', 'Utility yard', 'ACTIVE', 'HIGH', DATE '2018-11-03', NOW() - INTERVAL '90 days'),
  ('FIRE-0001', 'Fire pump controller', 'FIRE_SAFETY', 'Building 2 - Pump room', 'ACTIVE', 'MEDIUM', DATE '2017-06-15', NOW() - INTERVAL '90 days'),
  ('IT-0001', 'Core network switch', 'IT_EQUIPMENT', 'Data room 1', 'ACTIVE', 'MEDIUM', DATE '2022-01-10', NOW() - INTERVAL '90 days'),
  ('VAN-0001', 'Maintenance van', 'VEHICLE', 'Car park B', 'RETIRED', 'LOW', DATE '2012-09-30', NOW() - INTERVAL '90 days');

INSERT INTO work_orders (asset_id, title, description, type, priority, status, assigned_to, due_date, created_at, started_at, completed_at)
SELECT a.id, w.title, w.description, w.type, w.priority, w.status, w.assigned_to,
       CURRENT_DATE + w.due_offset, NOW() - (w.age_hours * INTERVAL '1 hour'),
       CASE WHEN w.status IN ('IN_PROGRESS', 'COMPLETED') THEN NOW() - ((w.age_hours - 2) * INTERVAL '1 hour') END,
       CASE WHEN w.status = 'COMPLETED' THEN NOW() - ((w.age_hours - w.repair_hours) * INTERVAL '1 hour') END
FROM (VALUES
  ('HVAC-0001', 'Compressor tripping', 'Unit trips every hour; cooling lost on floor 3', 'CORRECTIVE', 'CRITICAL', 'IN_PROGRESS', 'Ravi Kumar', 0, 20, 0),
  ('HVAC-0002', 'Quarterly filter change', NULL, 'PREVENTIVE', 'LOW', 'OPEN', NULL, 10, 30, 0),
  ('ELEV-0001', 'Door sensor fault', 'Doors reopen repeatedly at level 4', 'CORRECTIVE', 'HIGH', 'COMPLETED', 'Anita Rao', -2, 72, 9),
  ('ELEV-0001', 'Annual safety inspection', NULL, 'INSPECTION', 'MEDIUM', 'OPEN', 'Anita Rao', -1, 200, 0),
  ('GEN-0001', 'Monthly load test', NULL, 'PREVENTIVE', 'MEDIUM', 'OPEN', NULL, 5, 10, 0),
  ('GEN-0001', 'Fuel leak at pump', 'Small diesel leak near the fuel pump', 'CORRECTIVE', 'HIGH', 'COMPLETED', 'Ravi Kumar', -5, 150, 30),
  ('IT-0001', 'Firmware update', NULL, 'PREVENTIVE', 'LOW', 'CANCELLED', NULL, 3, 48, 0)
) AS w(asset_tag, title, description, type, priority, status, assigned_to, due_offset, age_hours, repair_hours)
JOIN assets a ON a.asset_tag = w.asset_tag;
