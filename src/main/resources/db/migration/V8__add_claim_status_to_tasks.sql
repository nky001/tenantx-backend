-- V8__add_claim_status_to_tasks.sql
-- Adds claim_status column to tasks table.

ALTER TABLE tasks ADD COLUMN claim_status VARCHAR(255) NOT NULL DEFAULT 'NONE';