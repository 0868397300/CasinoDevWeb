/*
  CHỈ DÙNG ĐỂ KIỂM TRA - KHÔNG CREATE/ALTER/UPDATE/DELETE.
  Thay @Username bằng tài khoản cần test.
*/

USE CasinoSimPlatform_Core;
GO

DECLARE @Username nvarchar(50) = N'Hoangdang365';
DECLARE @UserId bigint = (
    SELECT TOP 1 id
    FROM core.users
    WHERE username = @Username
);

SELECT @UserId AS user_id, @Username AS username;

-- Khoản hoàn trả đã nhận. ref_type = CASHBACK_GAME, ref_id = game_id.
SELECT TOP 50
       pc.id,
       pc.promotion_id,
       pc.user_id,
       pc.claim_at,
       pc.granted_chip,
       pc.ref_type,
       pc.ref_id AS game_id,
       g.name AS game_name,
       pc.required_wager,
       pc.current_wager,
       pc.wagering_status,
       pc.expires_at
FROM promo.promotion_claims pc
LEFT JOIN game.games g ON g.id = pc.ref_id
WHERE pc.user_id = @UserId
  AND pc.ref_type = N'CASHBACK_GAME'
ORDER BY pc.id DESC;

-- Ledger cộng CHIP hoàn trả.
SELECT TOP 50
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
GO

USE CasinoSimPlatform_History;
GO

DECLARE @HistoryUserId bigint = (
    SELECT TOP 1 id
    FROM CasinoSimPlatform_Core.core.users
    WHERE username = N'Hoangdang365'
);
DECLARE @StartOfWeek datetime2(3) = DATEADD(DAY, 1 - DATEPART(WEEKDAY, CAST(GETDATE() AS date)), CAST(CAST(GETDATE() AS date) AS datetime2));
-- Nếu DATEFIRST trên máy khác, có thể thay thời gian tuần bằng ngày trong giao diện.

SELECT r.game_id,
       SUM(b.total_stake) AS total_settled_turnover,
       FLOOR(SUM(b.total_stake) * 0.01) AS expected_cashback_1_percent,
       COUNT_BIG(*) AS settled_bet_count
FROM game.bets b
JOIN game.game_rounds r ON r.id = b.round_id
WHERE b.user_id = @HistoryUserId
  AND b.status = N'SETTLED'
  AND b.placed_at >= DATEADD(DAY, -7, SYSDATETIME())
GROUP BY r.game_id
ORDER BY total_settled_turnover DESC;
GO
