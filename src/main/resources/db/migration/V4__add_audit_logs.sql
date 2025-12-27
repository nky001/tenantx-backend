-- V4__add_audit_logs.sql
-- Adds audit_logs table for security, compliance, and investigation.
-- This table is tenant-aware, immutable, and serves as the source of truth for audit trails.

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    actor_user_id UUID,
    action TEXT NOT NULL,
    entity_type TEXT,
    entity_id UUID,
    metadata JSONB,
    trace_id TEXT,
    request_id TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_audit_org
        FOREIGN KEY (organization_id) REFERENCES organizations(id)
);

-- Indexes for efficient querying
CREATE INDEX idx_audit_logs_org_created ON audit_logs (organization_id, created_at);
CREATE INDEX idx_audit_logs_actor ON audit_logs (actor_user_id);
CREATE INDEX idx_audit_logs_action ON audit_logs (action);