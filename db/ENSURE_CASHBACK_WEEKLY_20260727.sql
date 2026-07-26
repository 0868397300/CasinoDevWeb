USE [CasinoSimPlatform_Core];
GO

/*
  Safe, idempotent seed for the Cashback tab.
  - Does NOT modify WEEKEND_REBATE_5 / WEEKEND_DEPOSIT.
  - Creates a separate weekly net-loss cashback program only when missing.
  - 1% of net loss per game; minimum 100 CHIP turnover; maximum 10,000 CHIP/game/week.
*/

IF NOT EXISTS (
    SELECT 1
    FROM [promo].[promotions]
    WHERE UPPER([code]) = N'CASHBACK_WEEKLY'
)
BEGIN
    INSERT INTO [promo].[promotions]
        ([code], [name], [thumbnail_url], [banner_url], [start_at], [end_at], [is_active], [description])
    VALUES
        (N'CASHBACK_WEEKLY',
         N'Weekly Cashback 1%',
         NULL,
         NULL,
         CAST(N'2026-01-01T00:00:00' AS datetime2),
         CAST(N'2035-12-31T23:59:59' AS datetime2),
         1,
         N'Hoàn 1% phần thua ròng theo từng game trong tuần. Tiền hoàn phải hoàn thành doanh số mở khóa trước khi rút.');
END;
GO

DECLARE @CashbackPromotionId bigint = (
    SELECT TOP (1) [id]
    FROM [promo].[promotions]
    WHERE UPPER([code]) = N'CASHBACK_WEEKLY'
    ORDER BY [id]
);

IF @CashbackPromotionId IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
       FROM [promo].[promotion_rules]
       WHERE [promotion_id] = @CashbackPromotionId
         AND UPPER([rule_type]) IN (N'LOSS_REBATE', N'LOSS_CASHBACK', N'CASHBACK')
   )
BEGIN
    INSERT INTO [promo].[promotion_rules]
        ([promotion_id], [rule_type], [params_json], [max_claims_per_user])
    VALUES
        (@CashbackPromotionId,
         N'LOSS_REBATE',
         N'{"cashbackPercent":1,"minTurnoverChip":100,"minLossChip":1,"maxRewardChip":10000}',
         0);
END;
GO

SELECT p.[id], p.[code], p.[name], p.[is_active], p.[start_at], p.[end_at],
       r.[rule_type], r.[params_json], r.[max_claims_per_user]
FROM [promo].[promotions] p
LEFT JOIN [promo].[promotion_rules] r ON r.[promotion_id] = p.[id]
WHERE UPPER(p.[code]) = N'CASHBACK_WEEKLY';
GO
