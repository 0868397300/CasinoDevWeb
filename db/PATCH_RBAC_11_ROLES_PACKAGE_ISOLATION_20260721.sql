USE CasinoSimPlatform_Core;
GO

SET XACT_ABORT ON;
GO

BEGIN TRANSACTION;

/* Chuẩn hóa đúng 11 role. Role id=4 là tài khoản marketing/seeding, không phải admin nội bộ. */
UPDATE core.roles SET code = N'PLAYER',          name = N'Player'          WHERE id = 1;
UPDATE core.roles SET code = N'SYS_ADMIN',       name = N'System Admin'    WHERE id = 2;
UPDATE core.roles SET code = N'CORE_ADMIN',      name = N'Core Admin'      WHERE id = 3;
UPDATE core.roles SET code = N'MARKETING_ADMIN', name = N'Marketing Admin' WHERE id = 4;
UPDATE core.roles SET code = N'ADMIN_AUDITOR',   name = N'Admin Auditor'   WHERE id = 5;
UPDATE core.roles SET code = N'GAME_MANAGER',    name = N'Game Manager'    WHERE id = 6;
UPDATE core.roles SET code = N'PAYMENT_ADMIN',   name = N'Payment Admin'   WHERE id = 7;
UPDATE core.roles SET code = N'PROMO_MANAGER',   name = N'Promo Manager'   WHERE id = 8;
UPDATE core.roles SET code = N'RISK_ANALYST',    name = N'Risk Analyst'    WHERE id = 9;
UPDATE core.roles SET code = N'SUPPORT_AGENT',   name = N'Support Agent'   WHERE id = 10;
UPDATE core.roles SET code = N'WALLET_ADMIN',    name = N'Wallet Admin'    WHERE id = 11;

/* Mỗi tài khoản chỉ giữ đúng một role. Nếu dữ liệu cũ bị gán nhiều role, giữ role có ưu tiên cao nhất. */
;WITH RankedRoles AS (
    SELECT
        ur.user_id,
        ur.role_id,
        ROW_NUMBER() OVER (
            PARTITION BY ur.user_id
            ORDER BY CASE UPPER(r.code)
                WHEN N'SYS_ADMIN'       THEN 1
                WHEN N'CORE_ADMIN'      THEN 2
                WHEN N'ADMIN_AUDITOR'   THEN 3
                WHEN N'GAME_MANAGER'    THEN 4
                WHEN N'PAYMENT_ADMIN'   THEN 5
                WHEN N'PROMO_MANAGER'   THEN 6
                WHEN N'RISK_ANALYST'    THEN 7
                WHEN N'SUPPORT_AGENT'   THEN 8
                WHEN N'WALLET_ADMIN'    THEN 9
                WHEN N'MARKETING_ADMIN' THEN 10
                WHEN N'CMS_ADMIN'       THEN 10
                WHEN N'PLAYER'          THEN 11
                ELSE 99
            END,
            ur.role_id
        ) AS rn
    FROM core.user_roles ur
    JOIN core.roles r ON r.id = ur.role_id
)
DELETE ur
FROM core.user_roles ur
JOIN RankedRoles rr
  ON rr.user_id = ur.user_id
 AND rr.role_id = ur.role_id
WHERE rr.rn > 1;

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'core.user_roles')
      AND name = N'UX_user_roles_one_role_per_user'
)
BEGIN
    CREATE UNIQUE INDEX UX_user_roles_one_role_per_user
        ON core.user_roles(user_id);
END;

COMMIT TRANSACTION;
GO

SELECT id, code, name
FROM core.roles
ORDER BY id;
GO

SELECT ur.user_id, COUNT(*) AS role_count
FROM core.user_roles ur
GROUP BY ur.user_id
HAVING COUNT(*) > 1;
GO

PRINT N'Hoàn tất chuẩn hóa 11 role và nguyên tắc một tài khoản - một role.';
GO
