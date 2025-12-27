-- V8__change_audit_metadata_to_text.sql
-- Changes audit_logs.metadata from JSONB to TEXT for simplicity.

ALTER TABLE audit_logs ALTER COLUMN metadata TYPE TEXT;