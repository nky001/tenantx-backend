ALTER TABLE audit_logs ALTER COLUMN organization_id DROP NOT NULL;

DROP INDEX IF EXISTS idx_audit_logs_org_created;
CREATE INDEX idx_audit_logs_org_created ON audit_logs (organization_id, created_at) WHERE organization_id IS NOT NULL;
