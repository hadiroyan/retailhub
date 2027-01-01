-- ============================================================================
-- V10: Add demo to users. The password of a demo account is public, so the account
--      itself cannot be changed or deleted.
-- ============================================================================

ALTER TABLE users ADD COLUMN demo BOOLEAN NOT NULL DEFAULT FALSE;
