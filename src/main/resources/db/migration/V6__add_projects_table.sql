-- V6__add_projects_table.sql
-- Adds projects table for project management.

CREATE TABLE projects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    name TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_project_org
        FOREIGN KEY (organization_id) REFERENCES organizations(id)
);

CREATE INDEX idx_projects_org ON projects(organization_id);