DO $$ BEGIN
IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_maintenance_status' AND conrelid = 'maintenance_records'::regclass) THEN
    ALTER TABLE maintenance_records ADD CONSTRAINT chk_maintenance_status CHECK (status IN ('OPEN', 'COMPLETED'));
END IF;
IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_maintenance_type' AND conrelid = 'maintenance_records'::regclass) THEN
    ALTER TABLE maintenance_records ADD CONSTRAINT chk_maintenance_type CHECK (type IN ('FAILURE', 'WEAR', 'MANUAL'));
END IF;
END $$;

-- At most one open maintenance record per machine
CREATE UNIQUE INDEX IF NOT EXISTS uq_open_maintenance_per_machine ON maintenance_records (machine_id) WHERE status = 'OPEN';
CREATE INDEX IF NOT EXISTS idx_maintenance_machine ON maintenance_records (machine_id, opened_at DESC);