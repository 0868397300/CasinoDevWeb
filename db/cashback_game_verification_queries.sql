/*
  CHỈ DÙNG ĐỂ KIỂM TRA - KHÔNG CREATE/ALTER/INSERT/UPDATE/DELETE.
  Chạy phần Core trên CasinoSimPlatform_Core.
  Thay @UserId bằng user cần test.
*/
USE CasinoSimPlatform_Core;
GO

DECLARE @UserId BIGINT = 1;

-- 1) Chương trình/rule hoàn trả đang có.
SELECT p.id, p.code, p.name, p.start_at, p.end_at, p.is_active,
       r.id AS rule_id, r.rule_type, r.params_json, r.max_claims_per_user
FROM promo.promotions p
LEFT JOIN promo.promotion_rules r ON r.promotion_id = p.id
WHERE UPPER(p.code) LIKE N'%REBATE%'
   OR UPPER(p.code) LIKE N'%CASHBACK%'
   OR UPPER(p.name) LIKE N'%HOÀN TRẢ%'
   OR UPPER(p.name) LIKE N'%HOAN TRA%'
ORDER BY p.id, r.id;

-- 2) Các lần nhận hoàn trả theo game.
SELECT TOP 100
       c.id AS claim_id,
       c.user_id,
       c.promotion_id,
       p.code AS promotion_code,
       c.claim_at,
       c.granted_chip,
       c.ref_type,
       c.ref_id AS game_id,
       g.name AS game_name,
       c.required_wager,
       c.current_wager,
       c.wagering_status,
       c.expires_at
FROM promo.promotion_claims c
JOIN promo.promotions p ON p.id = c.promotion_id
LEFT JOIN game.games g ON g.id = c.ref_id
WHERE c.user_id = @UserId
  AND c.ref_type = N'CASHBACK_GAME'
ORDER BY c.id DESC;

-- 3) Ledger cộng CHIP hoàn trả; một claim chỉ nên có một dòng.
SELECT TOP 100
       le.id,
       le.wallet_id,
       le.type,
       le.direction,
       le.amount,
       le.ref_type,
       le.ref_id AS promotion_claim_id,
       le.idempotency_key,
       le.created_at
FROM wallet.wallet_ledger_entries le
JOIN wallet.wallets w ON w.id = le.wallet_id
WHERE w.user_id = @UserId
  AND le.type = N'CASHBACK'
ORDER BY le.id DESC;

-- 4) Phát hiện claim hoàn trả bị cộng ledger trùng (kết quả đúng: không có dòng).
SELECT le.ref_id AS promotion_claim_id,
       COUNT(*) AS ledger_count,
       SUM(le.amount) AS total_credited
FROM wallet.wallet_ledger_entries le
JOIN wallet.wallets w ON w.id = le.wallet_id
WHERE w.user_id = @UserId
  AND le.type = N'CASHBACK'
  AND le.direction = N'CREDIT'
  AND le.ref_type = N'PROMOTION_CLAIM'
GROUP BY le.ref_id
HAVING COUNT(*) > 1;

-- 5) Số dư ví hiện tại.
SELECT id, user_id, available_balance, held_balance, lifetime_earned, updated_at
FROM wallet.wallets
WHERE user_id = @UserId;
GO

/*
  Chạy phần dưới trên CasinoSimPlatform_History để xem thống kê theo game trong tuần.
*/
USE CasinoSimPlatform_History;
GO

DECLARE @UserId BIGINT = 1;
DECLARE @WeekStart DATETIME2 = DATEADD(DAY, 1 - DATEPART(WEEKDAY, GETDATE()), CAST(CAST(GETDATE() AS DATE) AS DATETIME2));
-- Cách xác định thứ Hai độc lập DATEFIRST:
SET @WeekStart = DATEADD(DAY, -((DATEDIFF(DAY, '19000101', CAST(GETDATE() AS DATE))) % 7), CAST(CAST(GETDATE() AS DATE) AS DATETIME2));
DECLARE @WeekEnd DATETIME2 = DATEADD(DAY, 7, @WeekStart);

SELECT r.game_id,
       SUM(b.total_stake) AS turnover,
       SUM(ISNULL(pay.total_payout, 0)) AS payout,
       CASE
           WHEN SUM(b.total_stake) > SUM(ISNULL(pay.total_payout, 0))
               THEN SUM(b.total_stake) - SUM(ISNULL(pay.total_payout, 0))
           ELSE 0
       END AS net_loss
FROM game.bets b
JOIN game.game_rounds r ON r.id = b.round_id
OUTER APPLY (
    SELECT SUM(i.payout) AS total_payout
    FROM game.bet_items i
    WHERE i.bet_id = b.id
) pay
WHERE b.user_id = @UserId
  AND b.status = N'SETTLED'
  AND b.placed_at >= @WeekStart
  AND b.placed_at < @WeekEnd
GROUP BY r.game_id
ORDER BY net_loss DESC;
GO
