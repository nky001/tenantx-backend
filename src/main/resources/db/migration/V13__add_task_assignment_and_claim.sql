-- Add assignee and claim status to tasks table
ALTER TABLE tasks ADD COLUMN assignee_id UUID;
ALTER TABLE tasks ADD COLUMN claimant_id UUID;
ALTER TABLE tasks ADD COLUMN claim_status VARCHAR(20) NOT NULL DEFAULT 'NONE';

-- Add foreign key constraints
ALTER TABLE tasks ADD CONSTRAINT fk_tasks_assignee FOREIGN KEY (assignee_id) REFERENCES users(id);
ALTER TABLE tasks ADD CONSTRAINT fk_tasks_claimant FOREIGN KEY (claimant_id) REFERENCES users(id);