-- V5__add_otp_attempts.sql
-- Adds otp_attempts column to users table for limiting OTP reset attempts.

ALTER TABLE users ADD COLUMN otp_attempts INTEGER NOT NULL DEFAULT 0;