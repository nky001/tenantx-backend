-- V7__add_tasks_table.sql
-- Adds tasks table for task management.

CREATE TABLE tasks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    status TEXT NOT NULL DEFAULT 'TODO',
    project_id UUID NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_task_org
        FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_task_project
        FOREIGN KEY (project_id) REFERENCES projects(id)
);

CREATE INDEX idx_tasks_org ON tasks(organization_id);
CREATE INDEX idx_tasks_project ON tasks(project_id);