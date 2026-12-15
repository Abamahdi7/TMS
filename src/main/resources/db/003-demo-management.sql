CREATE TABLE IF NOT EXISTS demo_settings (
    id INT PRIMARY KEY,
    welcome_seen BOOLEAN NOT NULL DEFAULT FALSE,
    has_demo BOOLEAN NOT NULL DEFAULT FALSE
);
INSERT IGNORE INTO demo_settings (id) VALUES (1);
CREATE TABLE IF NOT EXISTS demo_records (
    entity VARCHAR(32) NOT NULL,
    record_id INT NOT NULL,
    PRIMARY KEY (entity, record_id)
);