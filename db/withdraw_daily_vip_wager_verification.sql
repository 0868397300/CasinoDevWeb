/*
  FILE KIỂM TRA - KHÔNG ALTER TABLE, KHÔNG UPDATE DỮ LIỆU.
  Chạy phần Core trong CasinoSimPlatform_Core.
  Chạy phần History trong CasinoSimPlatform_History.
*/

USE CasinoSimPlatform_Core;
GO

DECLARE @UserId BIGINT = 1;
DECLARE @StartOfDay DATETIME2 = CONVERT(DATE, GETDATE());
DECLARE @EndOfDay DATETIME2 = DATEADD(DAY, 1, @StartOfDay);

-- 1. VIP và hạn mức suy ra theo công thức 3 + VIP level, tối đa 15.
SELECT
    u.id AS user_id,
    u.username,
    ISNULL(vt.code, N'VIP0') AS vip_code,
    CASE
        WHEN ISNULL(vt.code, N'VIP0') LIKE N'VIP%'
             AND TRY_CONVERT(INT, SUBSTRING(ISNULL(vt.code, N'VIP0'), 4, 10)) IS NOT NULL
        THEN TRY_CONVERT(INT, SUBSTRING(ISNULL(vt.code, N'VIP0'), 4, 10))
        ELSE 0
    END AS vip_level,
    CASE
        WHEN 3 + CASE
                    WHEN ISNULL(vt.code, N'VIP0') LIKE N'VIP%'
                         AND TRY_CONVERT(INT, SUBSTRING(ISNULL(vt.code, N'VIP0'), 4, 10)) IS NOT NULL
                    THEN TRY_CONVERT(INT, SUBSTRING(ISNULL(vt.code, N'VIP0'), 4, 10))
                    ELSE 0
                 END > 15
        THEN 15
        ELSE 3 + CASE
                    WHEN ISNULL(vt.code, N'VIP0') LIKE N'VIP%'
                         AND TRY_CONVERT(INT, SUBSTRING(ISNULL(vt.code, N'VIP0'), 4, 10)) IS NOT NULL
                    THEN TRY_CONVERT(INT, SUBSTRING(ISNULL(vt.code, N'VIP0'), 4, 10))
                    ELSE 0
                 END
    END AS withdraw_times_per_day
FROM core.users u
LEFT JOIN promo.user_vip uv ON uv.user_id = u.id
LEFT JOIN promo.vip_tiers vt ON vt.id = uv.vip_tier_id
WHERE u.id = @UserId;

-- 2. Các lệnh rút hôm nay. Mỗi dòng đã gửi được tính là một lượt.
SELECT
    wr.id,
    wr.user_id,
    wr.amount_chip,
    wr.status,
    wr.created_at,
    wr.decided_at
FROM payment.withdraw_requests wr
WHERE wr.user_id = @UserId
  AND wr.created_at >= @StartOfDay
  AND wr.created_at < @EndOfDay
ORDER BY wr.created_at, wr.id;

SELECT COUNT(*) AS today_withdraw_count
FROM payment.withdraw_requests wr
WHERE wr.user_id = @UserId
  AND wr.created_at >= @StartOfDay
  AND wr.created_at < @EndOfDay;

-- 3. Đơn nạp thành công và CHIP đã cộng thực tế.
SELECT
    d.id,
    d.order_code,
    d.status,
    d.created_at,
    d.completed_at,
    d.selected_promotion_id,
    le.amount AS credited_chip,
    le.created_at AS ledger_created_at
FROM payment.deposit_orders d
LEFT JOIN wallet.wallet_ledger_entries le
  ON le.ref_type = N'DEPOSIT_ORDER'
 AND le.ref_id = d.id
 AND le.type = N'DEPOSIT'
 AND le.direction = N'CREDIT'
WHERE d.user_id = @UserId
  AND d.status = N'SUCCESS'
ORDER BY COALESCE(d.completed_at, d.created_at), d.id;

-- 4. Điều kiện cược khuyến mãi.
SELECT
    pc.id,
    pc.promotion_id,
    pc.claim_at,
    pc.granted_chip,
    pc.required_wager,
    pc.current_wager,
    pc.wagering_status,
    pc.ref_type,
    pc.ref_id
FROM promo.promotion_claims pc
WHERE pc.user_id = @UserId
ORDER BY pc.claim_at, pc.id;
GO

/*
USE CasinoSimPlatform_History;
GO
DECLARE @UserId BIGINT = 1;
SELECT id, user_id, total_stake, status, placed_at
FROM game.bets
WHERE user_id = @UserId
  AND status IN (N'PLACED', N'SETTLED')
ORDER BY placed_at, id;
GO
*/
