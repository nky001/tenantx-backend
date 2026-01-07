-- Delete duplicate refresh tokens, keeping the latest one per token
DELETE FROM refresh_tokens
WHERE id NOT IN (
    SELECT sub.id
    FROM (
        SELECT id, ROW_NUMBER() OVER (PARTITION BY token ORDER BY created_at DESC) AS rn
        FROM refresh_tokens
    ) sub
    WHERE sub.rn = 1
);

-- Add unique constraint on token
ALTER TABLE refresh_tokens ADD CONSTRAINT uq_refresh_token UNIQUE (token);