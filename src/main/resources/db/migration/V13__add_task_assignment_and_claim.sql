-- Add assignee and claimant columns to tasks table (claim_status already added in V8)
ALTER TABLE tasks ADD COLUMN IF NOT EXISTS assignee_id UUID;
ALTER TABLE tasks ADD COLUMN IF NOT EXISTS claimant_id UUID;

-- Add foreign key constraints (only if they don't exist)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE constraint_name = 'fk_tasks_assignee') THEN
        ALTER TABLE tasks ADD CONSTRAINT fk_tasks_assignee FOREIGN KEY (assignee_id) REFERENCES users(id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE constraint_name = 'fk_tasks_claimant') THEN
        ALTER TABLE tasks ADD CONSTRAINT fk_tasks_claimant FOREIGN KEY (claimant_id) REFERENCES users(id);
    END IF;
END $$;