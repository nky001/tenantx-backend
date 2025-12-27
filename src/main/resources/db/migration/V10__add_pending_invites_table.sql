-- V9__add_pending_invites_table.sql
-- Adds pending_invites table for tracking invitations sent to users who haven't registered yet.

CREATE TABLE pending_invites (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    email TEXT NOT NULL,
    role TEXT NOT NULL,
    invited_by UUID NOT NULL,
    invited_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_pending_invite_org
        FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_pending_invite_invited_by
        FOREIGN KEY (invited_by) REFERENCES users(id),
    CONSTRAINT uq_pending_invite_org_email UNIQUE (organization_id, email)
);

CREATE INDEX idx_pending_invites_org ON pending_invites (organization_id);
CREATE INDEX idx_pending_invites_email ON pending_invites (email);