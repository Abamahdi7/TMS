-- Apply once after schema.sql, using a database administrator account.
-- Existing lifecycle dates that were never recorded remain unknown.
CREATE TABLE IF NOT EXISTS client_periods (
    id INT AUTO_INCREMENT PRIMARY KEY,
    client_id INT NOT NULL,
    started_at DATETIME NOT NULL,
    ended_at DATETIME NULL,
    active_client_id INT GENERATED ALWAYS AS (CASE WHEN ended_at IS NULL THEN client_id END) STORED,
    UNIQUE KEY uq_client_open_period (active_client_id),
    KEY ix_client_period_history (client_id, started_at),
    FOREIGN KEY (client_id) REFERENCES clients(id)
);
INSERT INTO client_periods (client_id, started_at)
SELECT c.id, c.created_at FROM clients c WHERE c.archived = FALSE
AND NOT EXISTS (SELECT 1 FROM client_periods p WHERE p.client_id = c.id);

ALTER TABLE vehicles
    ADD COLUMN model VARCHAR(80),
    ADD COLUMN vehicle_condition VARCHAR(30),
    ADD COLUMN purchase_condition VARCHAR(10),
    ADD COLUMN purchase_date DATE;
ALTER TABLE drivers
    ADD COLUMN vehicle_id INT,
    ADD CONSTRAINT fk_driver_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id);