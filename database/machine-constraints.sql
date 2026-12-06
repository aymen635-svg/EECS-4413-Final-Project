-- Adds CYCLE_COMPLETE to the allowed machine statuses (safe to re-run)
ALTER TABLE machines DROP CONSTRAINT IF EXISTS chk_machine_status;
ALTER TABLE machines ADD CONSTRAINT chk_machine_status
    CHECK (status IN ('AVAILABLE', 'RESERVED', 'IN_USE', 'CYCLE_COMPLETE', 'OUT_OF_SERVICE'));