-- ============================================================
-- Migration: Backfill wallet OWNER memberships
-- Database: MariaDB 10.4+
--
-- Purpose:
-- 1. Register existing wallet owners as OWNER members.
-- 2. Correct the role of an owner already registered with
--    an incorrect role.
-- 3. Preserve existing EDITOR and VIEWER memberships.
-- 4. Allow safe repeated execution.
--
-- Execution: MANUAL, once per database environment.
-- Requirements:
-- - wallets and wallet_members tables must exist.
-- - Tables must use InnoDB.
-- - Application writes must be stopped during migration.
-- ============================================================

START TRANSACTION;

-- Step 1: Correct existing memberships belonging to
-- the actual wallet owner.

UPDATE wallet_members AS wm
INNER JOIN wallets AS w
    ON wm.wallet_id = w.id
    AND wm.user_id = w.owner_id
SET wm.role = 'OWNER'
WHERE wm.role <> 'OWNER';

-- Step 2: Insert missing owner memberships.
-- Existing memberships are not duplicated.

INSERT INTO wallet_members (
    wallet_id,
    user_id,
    role,
    joined_at
)
SELECT
    w.id,
    w.owner_id,
    'OWNER',
    w.created_at
FROM wallets AS w
WHERE NOT EXISTS (
    SELECT 1
    FROM wallet_members AS wm
    WHERE wm.wallet_id = w.id
      AND wm.user_id = w.owner_id
);

COMMIT;
